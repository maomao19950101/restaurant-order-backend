package com.restaurant.wechat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/customer/payment/wechat")
@RequiredArgsConstructor
public class WechatPayController {

    private final WechatPayService wechatPayService;
    private final ObjectMapper objectMapper;

    @PostMapping("/create")
    public Result<?> createPayment(@RequestBody Map<String, String> req) {
        String orderNo = req.get("orderNo");
        String openid = req.get("openid");
        String currency = req.getOrDefault("currency", "CNY");
        if (orderNo == null || orderNo.isEmpty()) {
            throw new BusinessException("订单号不能为空");
        }
        Map<String, Object> result = wechatPayService.createPrepayOrder(orderNo, openid, null, currency);
        return Result.ok(result);
    }

    @PostMapping("/notify")
    public ResponseEntity<Map<String, String>> handleNotify(@RequestBody String body) {
        try {
            JsonNode json = objectMapper.readTree(body);

            String eventType = json.has("event_type") ? json.get("event_type").asText() : "";
            if (!"TRANSACTION.SUCCESS".equals(eventType)) {
                return ResponseEntity.ok(Map.of("code", "SUCCESS", "message", "OK"));
            }

            JsonNode resource = json.get("resource");
            String ciphertext = resource.get("ciphertext").asText();
            String nonce = resource.get("nonce").asText();
            String associatedData = resource.get("associated_data").asText();

            String decrypted = wechatPayService.decryptNotification(ciphertext, nonce, associatedData);
            JsonNode txData = objectMapper.readTree(decrypted);

            String orderNo = txData.get("out_trade_no").asText();
            String transactionId = txData.get("transaction_id").asText();

            wechatPayService.handlePaymentCallback(orderNo, transactionId);

            return ResponseEntity.ok(Map.of("code", "SUCCESS", "message", "OK"));
        } catch (Exception e) {
            log.error("WeChat payment callback error", e);
            return ResponseEntity.ok(Map.of("code", "FAIL", "message", e.getMessage()));
        }
    }
}
