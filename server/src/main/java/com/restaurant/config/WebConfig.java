package com.restaurant.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final RateLimitConfig.RateLimitInterceptor rateLimitInterceptor;

    @Value("${restaurant.upload-dir:./uploads}")
    private String uploadDir;

    public WebConfig(AuthInterceptor authInterceptor, RateLimitConfig.RateLimitInterceptor rateLimitInterceptor) {
        this.authInterceptor = authInterceptor;
        this.rateLimitInterceptor = rateLimitInterceptor;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 限流拦截器（所有API）
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/swagger-ui/**", "/v3/api-docs/**", "/actuator/**");

        // 认证拦截器（管理端、超级管理端、厨房端）
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/admin/**", "/api/super/**", "/api/kitchen/**")
                .excludePathPatterns(
                        "/api/admin/login",
                        "/api/super/login",
                        "/api/admin/upload/**",  // 文件上传需要认证但已单独处理
                        "/api/customer/**",  // 顾客端不需要认证
                        "/swagger-ui/**",  // Swagger UI
                        "/v3/api-docs/**",  // OpenAPI文档
                        "/actuator/**"  // 健康检查
                );
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 配置静态资源映射，让上传的图片可以通过URL访问
        String uploadPath = Paths.get(uploadDir).toAbsolutePath().toUri().toString();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(uploadPath);
    }
}
