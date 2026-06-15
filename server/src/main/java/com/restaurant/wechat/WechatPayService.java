package com.restaurant.wechat;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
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
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class WechatPayService {

    private final WechatConfig wechatConfig;
    private final OrderMapper orderMapper;
    private final PaymentMapper paymentMapper;
    private final ObjectMapper objectMapper;

    private static final String API_BASE = "https://api.mch.weixin.qq.com";

    public Map<String, Object> createPrepayOrder(String orderNo, String openid, String clientIp) {
        return createPrepayOrder(orderNo, openid, clientIp, "CNY");
    }

    public Map<String, Object> createPrepayOrder(String orderNo, String openid, String clientIp, String currency) {
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) throw new BusinessException("订单不存在");
        if (order.getPaid() == 1) throw new BusinessException("订单已支付");

        boolean isHK = "HKD".equalsIgnoreCase(currency);
        if (isHK && !wechatConfig.hasHkConfig()) {
            throw new BusinessException("微信支付HK未配置");
        }

        String appId = isHK ? wechatConfig.getHk().getAppid() : wechatConfig.getAppid();
        String mchId = isHK ? wechatConfig.getHk().getMchId() : wechatConfig.getMchId();
        String privateKey = isHK ? wechatConfig.getHk().getPrivateKey() : wechatConfig.getPrivateKey();
        String certSerialNo = isHK ? wechatConfig.getHk().getCertSerialNo() : wechatConfig.getCertSerialNo();

        if (isMockMode() && !isHK) {
            return createMockPayment(orderNo, UUID.randomUUID().toString().replace("-", ""),
                    String.valueOf(System.currentTimeMillis() / 1000));
        }

        long amountCents = order.getTotalAmount().multiply(BigDecimal.valueOf(100)).longValue();
        String nonceStr = UUID.randomUUID().toString().replace("-", "");
        String timestamp = String.valueOf(System.currentTimeMillis() / 1000);

        try {
            String prepayId = callWechatPrepay(orderNo, openid, amountCents, nonceStr, clientIp,
                    currency, appId, mchId, privateKey, certSerialNo);
            String packageStr = "prepay_id=" + prepayId;
            String message = buildSignMessage(appId, timestamp, nonceStr, packageStr);
            String paySign = signWithRSA(message, privateKey);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("timeStamp", timestamp);
            result.put("nonceStr", nonceStr);
            result.put("package", packageStr);
            result.put("signType", "RSA");
            result.put("paySign", paySign);
            result.put("orderNo", orderNo);
            result.put("currency", currency);
            return result;
        } catch (Exception e) {
            log.error("WeChat Pay prepay failed (currency={})", currency, e);
            throw new BusinessException("创建支付失败: " + e.getMessage());
        }
    }

    private Map<String, Object> createMockPayment(String orderNo, String nonceStr, String timestamp) {
        log.warn("WeChat Pay: Mock mode. Configure wechat.mch-id and wechat.api-key-v3 for production.");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("timeStamp", timestamp);
        result.put("nonceStr", nonceStr);
        result.put("package", "prepay_id=mock_" + orderNo);
        result.put("signType", "RSA");
        result.put("paySign", "mock_sign");
        result.put("orderNo", orderNo);
        return result;
    }

    private String callWechatPrepay(String orderNo, String openid, long amountCents,
                                     String nonceStr, String clientIp,
                                     String currency, String appId, String mchId,
                                     String privateKey, String certSerialNo) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("appid", appId);
        body.put("mchid", mchId);
        body.put("description", "餐厅点餐-" + orderNo);
        body.put("out_trade_no", orderNo);
        body.put("notify_url", wechatConfig.getNotifyUrl());
        body.put("amount", Map.of("total", amountCents, "currency", currency));
        body.put("payer", Map.of("openid", openid));

        String jsonBody = objectMapper.writeValueAsString(body);
        String url = API_BASE + "/v3/pay/transactions/jsapi";
        String timestamp = String.valueOf(System.currentTimeMillis() / 1000);
        String nonce = UUID.randomUUID().toString().replace("-", "");
        String message = buildSignMessage("POST", "/v3/pay/transactions/jsapi", timestamp, nonce, jsonBody);
        String signature = signWithRSA(message, privateKey);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("Authorization", buildAuthHeader(timestamp, nonce, signature, mchId, certSerialNo))
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .timeout(Duration.ofSeconds(10))
                .build();

        HttpClient client = HttpClient.newHttpClient();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            log.error("WeChat prepay error: {} - {}", response.statusCode(), response.body());
            throw new BusinessException("微信下单失败: HTTP " + response.statusCode());
        }

        JsonNode json = objectMapper.readTree(response.body());
        return json.get("prepay_id").asText();
    }

    @Transactional
    public void handlePaymentCallback(String orderNo, String transactionId) {
        handlePaymentCallback(orderNo, transactionId, "CNY");
    }

    public void handlePaymentCallback(String orderNo, String transactionId, String currency) {
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            log.error("Payment callback: order not found: {}", orderNo);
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
            payment.setTransactionId(transactionId);
            payment.setPaymentMethod("wechat");
            payment.setCurrency(currency);
            payment.setPaidAt(LocalDateTime.now());
            paymentMapper.updateById(payment);
        }

        log.info("Payment confirmed: order={}, txId={}", orderNo, transactionId);
    }

    public String decryptNotification(String ciphertext, String nonce, String associatedData) throws Exception {
        if (isMockMode()) {
            log.warn("Mock mode: skipping notification decryption");
            return "{}";
        }

        javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
        byte[] key = wechatConfig.getApiV3Key().getBytes(StandardCharsets.UTF_8);
        javax.crypto.spec.GCMParameterSpec spec = new javax.crypto.spec.GCMParameterSpec(128, nonce.getBytes(StandardCharsets.UTF_8));
        cipher.init(javax.crypto.Cipher.DECRYPT_MODE, new javax.crypto.spec.SecretKeySpec(key, "AES"), spec);
        cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
        byte[] decrypted = cipher.doFinal(Base64.getDecoder().decode(ciphertext));
        return new String(decrypted, StandardCharsets.UTF_8);
    }

    private String signWithRSA(String message, String privateKeyPem) throws Exception {
        String cleanKey = privateKeyPem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] keyBytes = Base64.getDecoder().decode(cleanKey);
        PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(keyBytes);
        KeyFactory kf = KeyFactory.getInstance("RSA");
        PrivateKey privateKey = kf.generatePrivate(keySpec);

        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(privateKey);
        signature.update(message.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signature.sign());
    }

    private String buildSignMessage(String method, String url, String timestamp, String nonce, String body) {
        return method + "\n" + url + "\n" + timestamp + "\n" + nonce + "\n" + body + "\n";
    }

    private String buildSignMessage(String appid, String timestamp, String nonce, String packageStr) {
        return appid + "\n" + timestamp + "\n" + nonce + "\n" + packageStr + "\n";
    }

    private String buildAuthHeader(String timestamp, String nonce, String signature, String mchId, String certSerialNo) {
        return "WECHATPAY2-SHA256-RSA2048 "
                + "mchid=\"" + mchId + "\","
                + "nonce_str=\"" + nonce + "\","
                + "timestamp=\"" + timestamp + "\","
                + "serial_no=\"" + certSerialNo + "\","
                + "signature=\"" + signature + "\"";
    }

    private boolean isMockMode() {
        return wechatConfig.getMchId() == null
                || wechatConfig.getMchId().isEmpty()
                || wechatConfig.getMchId().startsWith("your-");
    }
}
