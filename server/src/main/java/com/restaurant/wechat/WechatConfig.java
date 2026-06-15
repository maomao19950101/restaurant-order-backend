package com.restaurant.wechat;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "wechat")
public class WechatConfig {
    private String appid;
    private String secret;
    private String mchId;
    private String apiKeyV3;
    private String notifyUrl;
    private String certPath;
    private String privateKey;
    private String certSerialNo;

    private HkConfig hk = new HkConfig();

    @Data
    public static class HkConfig {
        private String appid;
        private String mchId;
        private String apiKeyV3;
        private String privateKey;
        private String certSerialNo;
        private String notifyUrl;
    }

    public String getApiV3Key() {
        return apiKeyV3;
    }

    public boolean hasHkConfig() {
        return hk != null && hk.getAppid() != null && !hk.getAppid().isEmpty();
    }
}
