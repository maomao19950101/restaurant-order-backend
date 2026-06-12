package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.PlatformConfig;
import com.restaurant.entity.PlatformOrder;
import com.restaurant.mapper.PlatformConfigMapper;
import com.restaurant.mapper.PlatformOrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 外卖平台对接服务 - 处理美团、饿了么等平台对接
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformService {

    private final PlatformConfigMapper platformConfigMapper;
    private final PlatformOrderMapper platformOrderMapper;

    /**
     * 获取平台配置
     */
    public PlatformConfig getPlatformConfig(Long restaurantId, String platform) {
        return platformConfigMapper.selectOne(
                new LambdaQueryWrapper<PlatformConfig>()
                        .eq(PlatformConfig::getRestaurantId, restaurantId)
                        .eq(PlatformConfig::getPlatform, platform));
    }

    /**
     * 获取餐厅所有平台配置
     */
    public List<PlatformConfig> getPlatformConfigs(Long restaurantId) {
        return platformConfigMapper.selectList(
                new LambdaQueryWrapper<PlatformConfig>()
                        .eq(PlatformConfig::getRestaurantId, restaurantId));
    }

    /**
     * 保存平台配置
     */
    @Transactional
    public void savePlatformConfig(PlatformConfig config) {
        PlatformConfig existing = getPlatformConfig(config.getRestaurantId(), config.getPlatform());

        if (existing != null) {
            config.setId(existing.getId());
            config.setUpdatedAt(LocalDateTime.now());
            platformConfigMapper.updateById(config);
        } else {
            config.setCreatedAt(LocalDateTime.now());
            platformConfigMapper.insert(config);
        }

        log.info("保存平台配置: {} - {}", config.getRestaurantId(), config.getPlatform());
    }

    /**
     * 同步外卖订单（预留）
     */
    @Transactional
    public PlatformOrder syncOrder(Long restaurantId, String platform, String platformOrderId, String rawData) {
        // 检查是否已存在
        PlatformOrder existing = platformOrderMapper.selectOne(
                new LambdaQueryWrapper<PlatformOrder>()
                        .eq(PlatformOrder::getPlatform, platform)
                        .eq(PlatformOrder::getPlatformOrderId, platformOrderId));

        if (existing != null) {
            log.info("订单已存在: {} - {}", platform, platformOrderId);
            return existing;
        }

        // 创建平台订单记录
        PlatformOrder platformOrder = new PlatformOrder();
        platformOrder.setRestaurantId(restaurantId);
        platformOrder.setPlatform(platform);
        platformOrder.setPlatformOrderId(platformOrderId);
        platformOrder.setRawData(rawData);
        platformOrder.setCreatedAt(LocalDateTime.now());
        platformOrderMapper.insert(platformOrder);

        log.info("同步外卖订单: {} - {}", platform, platformOrderId);

        // TODO: 创建系统订单并关联
        // createSystemOrder(platformOrder);

        return platformOrder;
    }

    /**
     * 获取外卖订单列表
     */
    public List<PlatformOrder> getPlatformOrders(Long restaurantId, String platform, int page, int size) {
        LambdaQueryWrapper<PlatformOrder> wrapper = new LambdaQueryWrapper<PlatformOrder>()
                .eq(PlatformOrder::getRestaurantId, restaurantId);

        if (platform != null) {
            wrapper.eq(PlatformOrder::getPlatform, platform);
        }

        wrapper.orderByDesc(PlatformOrder::getCreatedAt);
        wrapper.last("LIMIT " + size + " OFFSET " + (page - 1) * size);

        return platformOrderMapper.selectList(wrapper);
    }

    /**
     * 更新外卖订单状态
     */
    @Transactional
    public void updateOrderStatus(Long orderId, String status) {
        PlatformOrder order = platformOrderMapper.selectById(orderId);
        if (order != null) {
            order.setStatus(status);
            order.setUpdatedAt(LocalDateTime.now());
            platformOrderMapper.updateById(order);
        }
    }

    /**
     * 接单（预留）
     */
    public void acceptOrder(Long restaurantId, String platform, String platformOrderId) {
        // TODO: 调用平台API确认接单
        log.info("接单: {} - {} - {}", restaurantId, platform, platformOrderId);
    }

    /**
     * 拒单（预留）
     */
    public void rejectOrder(Long restaurantId, String platform, String platformOrderId, String reason) {
        // TODO: 调用平台API拒单
        log.info("拒单: {} - {} - {} - {}", restaurantId, platform, platformOrderId, reason);
    }

    /**
     * 刷新平台Token（预留）
     */
    public void refreshToken(Long restaurantId, String platform) {
        // TODO: 调用平台API刷新Token
        log.info("刷新Token: {} - {}", restaurantId, platform);
    }
}
