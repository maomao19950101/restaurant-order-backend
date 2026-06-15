package com.restaurant.alipay;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.Order;
import com.restaurant.entity.Payment;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.mapper.PaymentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AlipayService {

    private final AlipayConfig alipayConfig;
    private final OrderMapper orderMapper;
    private final PaymentMapper paymentMapper;
    private final ObjectMapper objectMapper;

    public Map<String, Object> createPayOrder(String orderNo, String returnUrl) {
        return createPayOrder(orderNo, returnUrl, "CNY");
    }

    public Map<String, Object> createPayOrder(String orderNo, String returnUrl, String currency) {
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) throw new BusinessException("订单不存在");
        if (order.getPaid() == 1) throw new BusinessException("订单已支付");

        boolean isHK = "HKD".equalsIgnoreCase(currency);

        if (isHK && !alipayConfig.hasHkConfig()) {
            throw new BusinessException("AlipayHK未配置");
        }

        String appId = isHK ? alipayConfig.getHk().getAppId() : alipayConfig.getAppId();
        String notifyUrl = isHK ? alipayConfig.getHk().getNotifyUrl() : alipayConfig.getNotifyUrl();
        String gateway = isHK ? alipayConfig.getHk().getGateway() : alipayConfig.getGateway();
        String privKey = isHK ? alipayConfig.getHk().getPrivateKey() : alipayConfig.getPrivateKey();
        String pubKey = isHK ? alipayConfig.getHk().getAlipayPublicKey() : alipayConfig.getAlipayPublicKey();

        if (alipayConfig.isMockMode() && !isHK) {
            return createMockPayment(orderNo, order.getTotalAmount());
        }

        try {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("app_id", appId);
            params.put("method", "alipay.trade.precreate");
            params.put("charset", alipayConfig.getCharset());
            params.put("sign_type", alipayConfig.getSignType());
            params.put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            params.put("version", alipayConfig.getVersion());
            params.put("notify_url", notifyUrl);
            if (returnUrl != null) params.put("return_url", returnUrl);

            Map<String, String> bizContent = new LinkedHashMap<>();
            bizContent.put("out_trade_no", orderNo);
            bizContent.put("total_amount", order.getTotalAmount().setScale(2, BigDecimal.ROUND_HALF_UP).toString());
            bizContent.put("subject", "餐厅点餐-" + orderNo);
            bizContent.put("product_code", "QUICK_MSECURITY_PAY");
            if (isHK) bizContent.put("trans_currency", "HKD");
            params.put("biz_content", objectMapper.writeValueAsString(bizContent));

            String sign = sign(buildSignContent(params), privKey);
            params.put("sign", sign);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("orderNo", orderNo);
            result.put("totalAmount", order.getTotalAmount());
            result.put("currency", currency);
            result.put("params", params);
            result.put("payUrl", buildPayUrl(params, gateway));
            return result;
        } catch (Exception e) {
            log.error("Alipay prepay failed", e);
            throw new BusinessException("创建支付宝订单失败: " + e.getMessage());
        }
    }

    @Transactional
    public void handlePaymentCallback(Map<String, String> params) {
        String tradeStatus = params.get("trade_status");
        if (!"TRADE_SUCCESS".equals(tradeStatus) && !"TRADE_FINISHED".equals(tradeStatus)) {
            log.info("Alipay callback ignored: trade_status={}", tradeStatus);
            return;
        }

        String orderNo = params.get("out_trade_no");
        String tradeNo = params.get("trade_no");

        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            log.error("Alipay callback: order not found: {}", orderNo);
            return;
        }

        if (order.getPaid() == 1) {
            log.info("Alipay callback: order already paid: {}", orderNo);
            return;
        }

        order.setPaid(1);
        order.setStatus(0);
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);

        Payment payment = paymentMapper.selectOne(
                new LambdaQueryWrapper<Payment>().eq(Payment::getOrderId, order.getId()));
        if (payment != null) {
            payment.setStatus(1);
            payment.setTransactionId(tradeNo);
            payment.setPaymentMethod("alipay");
            String currency = params.getOrDefault("trans_currency", "CNY");
            payment.setCurrency(currency);
            payment.setPaidAt(LocalDateTime.now());
            paymentMapper.updateById(payment);
        }

        log.info("Alipay payment confirmed: order={}, tradeNo={}, currency={}", orderNo, tradeNo,
                params.getOrDefault("trans_currency", "CNY"));
    }

    public boolean verifySign(Map<String, String> params) {
        if (alipayConfig.isMockMode()) return true;

        try {
            String sign = params.remove("sign");
            String signType = params.remove("sign_type");
            String content = buildSignContent(params);
            params.put("sign", sign);
            if (signType != null) params.put("sign_type", signType);

            PublicKey publicKey = loadPublicKey(alipayConfig.getAlipayPublicKey());
            Signature signature = Signature.getInstance("SHA256WithRSA");
            signature.initVerify(publicKey);
            signature.update(content.getBytes(StandardCharsets.UTF_8));
            return signature.verify(Base64.getDecoder().decode(sign));
        } catch (Exception e) {
            log.error("Alipay sign verification failed", e);
            return false;
        }
    }

    private String sign(String content, String privateKey) throws Exception {
        PrivateKey pk = loadPrivateKey(privateKey);
        Signature signature = Signature.getInstance("SHA256WithRSA");
        signature.initSign(pk);
        signature.update(content.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signature.sign());
    }

    private PrivateKey loadPrivateKey(String key) throws Exception {
        String cleanKey = key.replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "").replaceAll("\\s+", "");
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(cleanKey)));
    }

    private PublicKey loadPublicKey(String key) throws Exception {
        String cleanKey = key.replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "").replaceAll("\\s+", "");
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(cleanKey)));
    }

    private String buildSignContent(Map<String, String> params) {
        return params.entrySet().stream()
                .filter(e -> e.getValue() != null && !e.getValue().isEmpty())
                .sorted(Map.Entry.comparingByKey())
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("&"));
    }

    private String buildPayUrl(Map<String, String> params, String gateway) {
        return params.entrySet().stream()
                .filter(e -> e.getValue() != null && !e.getValue().isEmpty())
                .map(e -> {
                    try { return e.getKey() + "=" + URLEncoder.encode(e.getValue(), "UTF-8"); }
                    catch (Exception ex) { return e.getKey() + "=" + e.getValue(); }
                })
                .collect(Collectors.joining("&", gateway + "?", ""));
    }

    private Map<String, Object> createMockPayment(String orderNo, BigDecimal amount) {
        log.warn("Alipay: Mock mode. Configure alipay.app-id and alipay.private-key for production.");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("totalAmount", amount);
        result.put("payUrl", "mock_alipay_url_" + orderNo);
        result.put("mock", true);
        return result;
    }
}
