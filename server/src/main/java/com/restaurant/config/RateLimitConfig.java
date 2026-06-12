package com.restaurant.config;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * API限流配置 - 使用Bucket4j实现令牌桶限流
 */
@Slf4j
@Configuration
public class RateLimitConfig {

    @Value("${rate-limit.enabled:true}")
    private boolean enabled;

    @Value("${rate-limit.default.requests:100}")
    private int defaultRequests;

    @Value("${rate-limit.default.duration:60}")
    private int defaultDuration;

    // 存储每个IP的令牌桶
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    /**
     * 获取或创建令牌桶
     */
    private Bucket resolveBucket(String clientIp, String requestUri) {
        String key = clientIp + ":" + requestUri;
        return buckets.computeIfAbsent(key, k -> {
            // 根据接口设置不同的限流策略
            Bandwidth limit = getBandwidthForUri(requestUri);
            return Bucket.builder().addLimit(limit).build();
        });
    }

    /**
     * 根据URI获取限流策略
     */
    private Bandwidth getBandwidthForUri(String uri) {
        // 登录接口：5次/5分钟
        if (uri.contains("/login")) {
            return Bandwidth.classic(5, Refill.greedy(5, Duration.ofMinutes(5)));
        }
        // 支付接口：5次/分钟
        if (uri.contains("/payment")) {
            return Bandwidth.classic(5, Refill.greedy(5, Duration.ofMinutes(1)));
        }
        // 下单接口：10次/分钟
        if (uri.contains("/order")) {
            return Bandwidth.classic(10, Refill.greedy(10, Duration.ofMinutes(1)));
        }
        // 默认：100次/分钟
        return Bandwidth.classic(defaultRequests, Refill.greedy(defaultRequests, Duration.ofSeconds(defaultDuration)));
    }

    /**
     * 获取客户端真实IP
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 多个代理时取第一个
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    /**
     * 限流拦截器
     */
    public class RateLimitInterceptor implements HandlerInterceptor {

        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
            if (!enabled) {
                return true;
            }

            // OPTIONS请求放行
            if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
                return true;
            }

            String clientIp = getClientIp(request);
            String requestUri = request.getRequestURI();

            // 只对API接口限流
            if (!requestUri.startsWith("/api/")) {
                return true;
            }

            Bucket bucket = resolveBucket(clientIp, requestUri);

            if (bucket.tryConsume(1)) {
                return true;
            }

            // 限流触发
            log.warn("API限流触发: IP={}, URI={}", clientIp, requestUri);
            response.setStatus(429);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":429,\"message\":\"请求过于频繁，请稍后再试\"}");
            return false;
        }
    }

    /**
     * 创建限流拦截器Bean
     */
    @org.springframework.context.annotation.Bean
    public RateLimitInterceptor rateLimitInterceptor() {
        return new RateLimitInterceptor();
    }
}
