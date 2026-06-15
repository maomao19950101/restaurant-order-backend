package com.restaurant.alipay;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "alipay")
public class AlipayConfig {
    private String appId;
    private String privateKey;
    private String alipayPublicKey;
    private String notifyUrl;
    private String gateway = "https://openapi.alipay.com/gateway.do";
    private String signType = "RSA2";
    private String charset = "UTF-8";
    private String format = "json";
    private String version = "1.0";

    private HkConfig hk = new HkConfig();

    @Data
    public static class HkConfig {
        private String appId;
        private String privateKey;
        private String alipayPublicKey;
        private String notifyUrl;
        private String gateway = "https://openapi-hk.alipay.com/gateway.do";
    }

    public boolean isMockMode() {
        return appId == null || appId.isEmpty() || appId.startsWith("your-");
    }

    public boolean hasHkConfig() {
        return hk != null && hk.getAppId() != null && !hk.getAppId().isEmpty();
    }
}
