package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.alipay.AlipayConfig;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import com.restaurant.wechat.WechatConfig;
import com.restaurant.websocket.OrderNotificationService;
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
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final DishMapper dishMapper;
    private final PaymentMapper paymentMapper;
    private final DiningTableMapper tableMapper;
    private final OrderNotificationService notificationService;
    private final WechatConfig wechatConfig;
    private final AlipayConfig alipayConfig;
    private final ObjectMapper objectMapper;

    private static final String WECHAT_API = "https://api.mch.weixin.qq.com";

    @Transactional
    public Map<String, Object> refundOrder(Long orderId, String reason, boolean fullRefund) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) throw new BusinessException("订单不存在");

        if (order.getStatus() < 0 || order.getStatus() == 5) {
            throw new BusinessException("当前订单状态不可退款");
        }

        if (order.getPaid() != 1) {
            throw new BusinessException("订单未支付，无需退款");
        }

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));

        BigDecimal refundAmount = BigDecimal.ZERO;
        int refundItemCount = 0;

        if (fullRefund) {
            refundAmount = order.getTotalAmount();
            refundItemCount = order.getItemCount();
            for (OrderItem item : items) {
                restoreStock(item);
                item.setStatus(3);
                orderItemMapper.updateById(item);
            }
            order.setStatus(5);
        } else {
            for (OrderItem item : items) {
                if (item.getStatus() < 2) {
                    refundAmount = refundAmount.add(item.getSubtotal());
                    refundItemCount += item.getQuantity();
                    restoreStock(item);
                    item.setStatus(3);
                    orderItemMapper.updateById(item);
                }
            }
            if (items.stream().allMatch(i -> i.getStatus() == 3)) {
                order.setStatus(5);
            }
        }

        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);

        Payment payment = paymentMapper.selectOne(
                new LambdaQueryWrapper<Payment>().eq(Payment::getOrderId, order.getId()));
        if (payment != null) {
            payment.setStatus(2);
            paymentMapper.updateById(payment);
        }

        if (order.getTableId() != null) {
            DiningTable table = tableMapper.selectById(order.getTableId());
            if (table != null) {
                table.setStatus(0);
                tableMapper.updateById(table);
            }
        }

        callRefundApi(order, payment, refundAmount, reason);

        notificationService.notifyCustomer(order.getOrderNo(), Map.of(
                "type", "REFUND", "refundAmount", refundAmount, "reason", reason));

        log.info("Order refunded: {}, amount: {}, reason: {}", order.getOrderNo(), refundAmount, reason);

        return Map.of(
                "orderNo", order.getOrderNo(),
                "refundAmount", refundAmount,
                "refundItemCount", refundItemCount,
                "reason", reason);
    }

    private void callRefundApi(Order order, Payment payment, BigDecimal refundAmount, String reason) {
        if (payment == null || payment.getTransactionId() == null) {
            log.warn("No payment/transactionId for order {}, skip API refund", order.getOrderNo());
            return;
        }

        String paymentMethod = payment.getPaymentMethod();
        boolean isHK = isHongKongPayment(payment);

        try {
            if ("wechat".equals(paymentMethod)) {
                callWechatRefund(order, payment, refundAmount, reason, isHK);
            } else if ("alipay".equals(paymentMethod)) {
                callAlipayRefund(order, payment, refundAmount, reason, isHK);
            }
        } catch (Exception e) {
            log.error("Refund API call failed for order {}, method={}: {}",
                    order.getOrderNo(), paymentMethod, e.getMessage());
        }
    }

    private void callWechatRefund(Order order, Payment payment, BigDecimal refundAmount,
                                   String reason, boolean isHK) throws Exception {
        String mchId = isHK ? wechatConfig.getHk().getMchId() : wechatConfig.getMchId();
        String privateKey = isHK ? wechatConfig.getHk().getPrivateKey() : wechatConfig.getPrivateKey();
        String certSerialNo = isHK ? wechatConfig.getHk().getCertSerialNo() : wechatConfig.getCertSerialNo();
        String apiUrl = isHK
                ? WECHAT_API + "/v3/refund/hk/refunds"
                : WECHAT_API + "/v3/refund/domestic/refunds";

        long amountCents = refundAmount.multiply(BigDecimal.valueOf(100)).longValue();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("out_trade_no", order.getOrderNo());
        body.put("out_refund_no", "REF_" + order.getOrderNo() + "_" + System.currentTimeMillis());
        body.put("reason", reason);
        body.put("notify_url", wechatConfig.getNotifyUrl());
        body.put("amount", Map.of(
                "refund", amountCents,
                "total", order.getTotalAmount().multiply(BigDecimal.valueOf(100)).longValue(),
                "currency", isHK ? "HKD" : "CNY"));

        String jsonBody = objectMapper.writeValueAsString(body);
        String timestamp = String.valueOf(System.currentTimeMillis() / 1000);
        String nonce = UUID.randomUUID().toString().replace("-", "");
        String message = "POST\n/v3/refund/" + (isHK ? "hk" : "domestic") + "/refund\n"
                + timestamp + "\n" + nonce + "\n" + jsonBody + "\n";
        String signature = signRSA(message, privateKey);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("Authorization", "WECHATPAY2-SHA256-RSA2048 "
                        + "mchid=\"" + mchId + "\","
                        + "nonce_str=\"" + nonce + "\","
                        + "timestamp=\"" + timestamp + "\","
                        + "serial_no=\"" + certSerialNo + "\","
                        + "signature=\"" + signature + "\"")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .timeout(Duration.ofSeconds(10))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        log.info("WeChat {} refund response: {}", isHK ? "HK" : "CNY", response.body());
    }

    private void callAlipayRefund(Order order, Payment payment, BigDecimal refundAmount,
                                   String reason, boolean isHK) throws Exception {
        String appId = isHK ? alipayConfig.getHk().getAppId() : alipayConfig.getAppId();
        String privKey = isHK ? alipayConfig.getHk().getPrivateKey() : alipayConfig.getPrivateKey();
        String gateway = isHK ? alipayConfig.getHk().getGateway() : alipayConfig.getGateway();

        Map<String, String> params = new LinkedHashMap<>();
        params.put("app_id", appId);
        params.put("method", "alipay.trade.refund");
        params.put("charset", "UTF-8");
        params.put("sign_type", "RSA2");
        params.put("timestamp", LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        params.put("version", "1.0");

        Map<String, String> bizContent = new LinkedHashMap<>();
        bizContent.put("out_trade_no", order.getOrderNo());
        bizContent.put("refund_amount", refundAmount.setScale(2, BigDecimal.ROUND_HALF_UP).toString());
        bizContent.put("refund_reason", reason);
        params.put("biz_content", objectMapper.writeValueAsString(bizContent));

        String signContent = params.entrySet().stream()
                .filter(e -> e.getValue() != null && !e.getValue().isEmpty())
                .sorted(Map.Entry.comparingByKey())
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("&"));
        params.put("sign", signRSA(signContent, privKey));

        String formBody = params.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("&"));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(gateway))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formBody, StandardCharsets.UTF_8))
                .timeout(Duration.ofSeconds(10))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        log.info("Alipay {} refund response: {}", isHK ? "HK" : "CNY", response.body());
    }

    private boolean isHongKongPayment(Payment payment) {
        return payment.getCurrency() != null && "HKD".equalsIgnoreCase(payment.getCurrency());
    }

    private String signRSA(String content, String privateKeyPem) throws Exception {
        String cleanKey = privateKeyPem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "").replaceAll("\\s+", "");
        PrivateKey pk = KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(cleanKey)));
        Signature sig = Signature.getInstance("SHA256WithRSA");
        sig.initSign(pk);
        sig.update(content.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(sig.sign());
    }

    private void restoreStock(OrderItem item) {
        if (item.getDishId() == null) return;
        Dish dish = dishMapper.selectById(item.getDishId());
        if (dish != null && dish.getStock() >= 0) {
            dish.setStock(dish.getStock() + item.getQuantity());
            dish.setSales(Math.max(0, dish.getSales() - item.getQuantity()));
            dishMapper.updateById(dish);
        }
    }
}
