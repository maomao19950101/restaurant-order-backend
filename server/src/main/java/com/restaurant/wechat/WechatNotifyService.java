package com.restaurant.wechat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class WechatNotifyService {

    private final WechatConfig wechatConfig;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    private static final String TOKEN_KEY = "wechat:access_token";
    private static final String API_BASE = "https://api.weixin.qq.com";

    public void sendOrderStatusNotify(String openid, String orderNo, String statusText, String amount) {
        if (isMockMode()) {
            log.info("Mock mode: skip template message to {}", openid);
            return;
        }

        try {
            String accessToken = getAccessToken();
            String url = API_BASE + "/cgi-bin/message/subscribe/send?access_token=" + accessToken;

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("touser", openid);
            body.put("template_id", getOrderTemplateId());
            body.put("page", "/customer/order/" + orderNo);
            body.put("data", Map.of(
                    "character_string1", Map.of("value", orderNo),
                    "thing2", Map.of("value", statusText),
                    "amount3", Map.of("value", amount + "元"),
                    "time4", Map.of("value", java.time.LocalDateTime.now().format(
                            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
            ));

            sendRequest(url, objectMapper.writeValueAsString(body));
        } catch (Exception e) {
            log.error("Failed to send template message", e);
        }
    }

    public void sendNewOrderNotify(String openid, String orderNo, String tableNo, String itemCount) {
        if (isMockMode()) {
            log.info("Mock mode: skip new order notification to {}", openid);
            return;
        }

        try {
            String accessToken = getAccessToken();
            String url = API_BASE + "/cgi-bin/message/subscribe/send?access_token=" + accessToken;

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("touser", openid);
            body.put("template_id", getNewOrderTemplateId());
            body.put("page", "/merchant/order/" + orderNo);
            body.put("data", Map.of(
                    "character_string1", Map.of("value", orderNo),
                    "thing2", Map.of("value", tableNo + "号桌"),
                    "number3", Map.of("value", itemCount),
                    "time4", Map.of("value", java.time.LocalDateTime.now().format(
                            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
            ));

            sendRequest(url, objectMapper.writeValueAsString(body));
        } catch (Exception e) {
            log.error("Failed to send new order notification", e);
        }
    }

    private String getAccessToken() throws Exception {
        String cached = redisTemplate.opsForValue().get(TOKEN_KEY);
        if (cached != null) return cached;

        String url = String.format(
                "%s/cgi-bin/token?grant_type=client_credential&appid=%s&secret=%s",
                API_BASE, wechatConfig.getAppid(), wechatConfig.getSecret());

        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .timeout(Duration.ofSeconds(5))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        JsonNode json = objectMapper.readTree(response.body());

        if (json.has("access_token")) {
            String token = json.get("access_token").asText();
            int expiresIn = json.get("expires_in").asInt();
            redisTemplate.opsForValue().set(TOKEN_KEY, token, expiresIn - 300, TimeUnit.SECONDS);
            return token;
        }

        throw new RuntimeException("Failed to get access_token: " + response.body());
    }

    private void sendRequest(String url, String body) throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .timeout(Duration.ofSeconds(5))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        JsonNode json = objectMapper.readTree(response.body());

        if (json.has("errcode") && json.get("errcode").asInt() != 0) {
            log.error("Template message error: {}", response.body());
        } else {
            log.info("Template message sent to {}", url.contains("touser") ? "user" : "merchant");
        }
    }

    private String getOrderTemplateId() {
        return System.getenv("WECHAT_ORDER_TEMPLATE_ID") != null
                ? System.getenv("WECHAT_ORDER_TEMPLATE_ID") : "";
    }

    private String getNewOrderTemplateId() {
        return System.getenv("WECHAT_NEW_ORDER_TEMPLATE_ID") != null
                ? System.getenv("WECHAT_NEW_ORDER_TEMPLATE_ID") : "";
    }

    private boolean isMockMode() {
        return wechatConfig.getAppid() == null
                || wechatConfig.getAppid().isEmpty()
                || wechatConfig.getAppid().startsWith("your-");
    }
}
