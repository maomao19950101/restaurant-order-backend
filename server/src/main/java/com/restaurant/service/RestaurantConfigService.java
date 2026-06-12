package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.entity.CommonRemark;
import com.restaurant.entity.RestaurantConfig;
import com.restaurant.mapper.CommonRemarkMapper;
import com.restaurant.mapper.RestaurantConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 餐厅配置服务 - 处理常用备注、起送价、满减等配置
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RestaurantConfigService {

    private final CommonRemarkMapper commonRemarkMapper;
    private final RestaurantConfigMapper restaurantConfigMapper;

    /**
     * 获取常用备注列表
     */
    public List<CommonRemark> getCommonRemarks(Long restaurantId) {
        return commonRemarkMapper.selectList(
                new LambdaQueryWrapper<CommonRemark>()
                        .eq(CommonRemark::getRestaurantId, restaurantId)
                        .eq(CommonRemark::getStatus, 1)
                        .orderByAsc(CommonRemark::getSortOrder));
    }

    /**
     * 保存常用备注
     */
    @Transactional
    public void saveCommonRemarks(Long restaurantId, List<String> remarks) {
        // 删除旧备注
        commonRemarkMapper.delete(
                new LambdaQueryWrapper<CommonRemark>()
                        .eq(CommonRemark::getRestaurantId, restaurantId));

        // 保存新备注
        for (int i = 0; i < remarks.size(); i++) {
            CommonRemark remark = new CommonRemark();
            remark.setRestaurantId(restaurantId);
            remark.setContent(remarks.get(i));
            remark.setSortOrder(i + 1);
            remark.setStatus(1);
            commonRemarkMapper.insert(remark);
        }
    }

    /**
     * 获取餐厅配置
     */
    public Map<String, String> getRestaurantConfigs(Long restaurantId) {
        List<RestaurantConfig> configs = restaurantConfigMapper.selectList(
                new LambdaQueryWrapper<RestaurantConfig>()
                        .eq(RestaurantConfig::getRestaurantId, restaurantId));

        Map<String, String> configMap = new HashMap<>();
        for (RestaurantConfig config : configs) {
            configMap.put(config.getConfigKey(), config.getConfigValue());
        }
        return configMap;
    }

    /**
     * 获取起送价
     */
    public BigDecimal getMinOrderAmount(Long restaurantId) {
        Map<String, String> configs = getRestaurantConfigs(restaurantId);
        String value = configs.get("min_order_amount");
        return value != null ? new BigDecimal(value) : BigDecimal.ZERO;
    }

    /**
     * 获取满减规则
     */
    public List<Map<String, Object>> getFullReductionRules(Long restaurantId) {
        Map<String, String> configs = getRestaurantConfigs(restaurantId);
        List<Map<String, Object>> rules = new ArrayList<>();

        for (int i = 1; i <= 10; i++) {
            String key = "full_reduction_" + i;
            String value = configs.get(key);
            if (value != null && value.contains(":")) {
                String[] parts = value.split(":");
                if (parts.length == 2) {
                    try {
                        BigDecimal threshold = new BigDecimal(parts[0]);
                        BigDecimal discount = new BigDecimal(parts[1]);
                        Map<String, Object> rule = new LinkedHashMap<>();
                        rule.put("threshold", threshold);
                        rule.put("discount", discount);
                        rule.put("description", "满" + threshold.intValue() + "减" + discount.intValue());
                        rules.add(rule);
                    } catch (NumberFormatException e) {
                        // 忽略无效配置
                    }
                }
            }
        }

        return rules;
    }

    /**
     * 计算凑单信息
     */
    public Map<String, Object> calculateCartTips(Long restaurantId, BigDecimal cartAmount) {
        Map<String, Object> result = new LinkedHashMap<>();

        // 起送价提示
        BigDecimal minOrderAmount = getMinOrderAmount(restaurantId);
        if (minOrderAmount.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal diff = minOrderAmount.subtract(cartAmount);
            if (diff.compareTo(BigDecimal.ZERO) > 0) {
                result.put("minOrderAmount", minOrderAmount);
                result.put("amountToMinOrder", diff);
                result.put("minOrderTip", "还差¥" + diff.setScale(0, BigDecimal.ROUND_UP) + "起送");
            } else {
                result.put("minOrderAmount", minOrderAmount);
                result.put("amountToMinOrder", BigDecimal.ZERO);
                result.put("minOrderTip", "已满起送价");
            }
        }

        // 满减提示
        List<Map<String, Object>> rules = getFullReductionRules(restaurantId);
        if (!rules.isEmpty()) {
            // 找到下一个可享受的满减
            for (Map<String, Object> rule : rules) {
                BigDecimal threshold = (BigDecimal) rule.get("threshold");
                BigDecimal discount = (BigDecimal) rule.get("discount");
                BigDecimal diff = threshold.subtract(cartAmount);

                if (diff.compareTo(BigDecimal.ZERO) > 0) {
                    result.put("nextReduction", rule);
                    result.put("amountToReduction", diff);
                    result.put("reductionTip", "再加¥" + diff.setScale(0, BigDecimal.ROUND_UP) + "减¥" + discount.intValue());
                    break;
                }
            }

            // 当前已享受的满减
            BigDecimal currentDiscount = BigDecimal.ZERO;
            for (Map<String, Object> rule : rules) {
                BigDecimal threshold = (BigDecimal) rule.get("threshold");
                BigDecimal discount = (BigDecimal) rule.get("discount");
                if (cartAmount.compareTo(threshold) >= 0) {
                    currentDiscount = discount;
                }
            }
            if (currentDiscount.compareTo(BigDecimal.ZERO) > 0) {
                result.put("currentDiscount", currentDiscount);
                result.put("currentDiscountTip", "已享立减¥" + currentDiscount.intValue());
            }

            result.put("allRules", rules);
        }

        return result;
    }

    /**
     * 保存餐厅配置
     */
    @Transactional
    public void saveRestaurantConfig(Long restaurantId, String configKey, String configValue, String description) {
        RestaurantConfig existing = restaurantConfigMapper.selectOne(
                new LambdaQueryWrapper<RestaurantConfig>()
                        .eq(RestaurantConfig::getRestaurantId, restaurantId)
                        .eq(RestaurantConfig::getConfigKey, configKey));

        if (existing != null) {
            existing.setConfigValue(configValue);
            if (description != null) {
                existing.setDescription(description);
            }
            restaurantConfigMapper.updateById(existing);
        } else {
            RestaurantConfig config = new RestaurantConfig();
            config.setRestaurantId(restaurantId);
            config.setConfigKey(configKey);
            config.setConfigValue(configValue);
            config.setDescription(description);
            restaurantConfigMapper.insert(config);
        }
    }
}
