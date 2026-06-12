package com.restaurant.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.entity.Dish;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 动态定价服务 - 根据时段返回对应价格
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PricingService {

    private final ObjectMapper objectMapper;

    /**
     * 获取菜品当前生效价格
     * @param dish 菜品
     * @return 当前价格
     */
    public BigDecimal getCurrentPrice(Dish dish) {
        if (dish == null) {
            return BigDecimal.ZERO;
        }

        // 如果没有设置动态定价，返回基础价格
        if (dish.getPeakPrice() == null && dish.getOffPeakPrice() == null) {
            return dish.getPrice();
        }

        // 判断当前是否为高峰时段
        boolean isPeak = isPeakHour(dish.getPeakHours());

        if (isPeak && dish.getPeakPrice() != null) {
            return dish.getPeakPrice();
        } else if (!isPeak && dish.getOffPeakPrice() != null) {
            return dish.getOffPeakPrice();
        }

        return dish.getPrice();
    }

    /**
     * 判断当前是否为高峰时段
     * @param peakHoursJson 高峰时段JSON
     * @return 是否为高峰时段
     */
    public boolean isPeakHour(String peakHoursJson) {
        if (peakHoursJson == null || peakHoursJson.isEmpty()) {
            return false;
        }

        try {
            List<Map<String, String>> peakHours = objectMapper.readValue(peakHoursJson,
                    new TypeReference<List<Map<String, String>>>() {});

            LocalTime now = LocalTime.now();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm");

            for (Map<String, String> period : peakHours) {
                String startStr = period.get("start");
                String endStr = period.get("end");

                if (startStr != null && endStr != null) {
                    LocalTime start = LocalTime.parse(startStr, formatter);
                    LocalTime end = LocalTime.parse(endStr, formatter);

                    // 判断当前时间是否在高峰时段内
                    if (now.isAfter(start) && now.isBefore(end)) {
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            log.warn("解析高峰时段失败: {}", peakHoursJson, e);
        }

        return false;
    }

    /**
     * 填充菜品的动态定价信息
     * @param dish 菜品
     * @return 填充后的菜品
     */
    public Dish fillPricingInfo(Dish dish) {
        if (dish == null) {
            return null;
        }

        boolean isPeak = isPeakHour(dish.getPeakHours());
        BigDecimal currentPrice = getCurrentPrice(dish);

        dish.setIsPeakHour(isPeak);
        dish.setCurrentPrice(currentPrice);

        // 设置价格标签
        if (dish.getPeakPrice() != null || dish.getOffPeakPrice() != null) {
            if (isPeak && dish.getPeakPrice() != null) {
                dish.setPriceLabel("高峰价");
            } else if (!isPeak && dish.getOffPeakPrice() != null) {
                dish.setPriceLabel("闲时价");
            } else {
                dish.setPriceLabel("原价");
            }
        } else {
            dish.setPriceLabel(null);
        }

        return dish;
    }

    /**
     * 批量填充菜品的动态定价信息
     * @param dishes 菜品列表
     * @return 填充后的菜品列表
     */
    public List<Dish> fillPricingInfo(List<Dish> dishes) {
        if (dishes == null) {
            return null;
        }

        for (Dish dish : dishes) {
            fillPricingInfo(dish);
        }

        return dishes;
    }

    /**
     * 解析高峰时段JSON
     * @param peakHoursJson 高峰时段JSON
     * @return 高峰时段列表
     */
    public List<Map<String, String>> parsePeakHours(String peakHoursJson) {
        if (peakHoursJson == null || peakHoursJson.isEmpty()) {
            return List.of();
        }

        try {
            return objectMapper.readValue(peakHoursJson,
                    new TypeReference<List<Map<String, String>>>() {});
        } catch (Exception e) {
            log.warn("解析高峰时段失败: {}", peakHoursJson, e);
            return List.of();
        }
    }
}
