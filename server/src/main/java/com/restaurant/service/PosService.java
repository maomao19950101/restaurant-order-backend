package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.entity.Order;
import com.restaurant.entity.OrderItem;
import com.restaurant.entity.PosConfig;
import com.restaurant.mapper.OrderItemMapper;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.mapper.PosConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 收银台服务 - 处理收银相关业务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PosService {

    private final PosConfigMapper posConfigMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;

    /**
     * 获取收银台配置
     */
    public PosConfig getPosConfig(Long restaurantId) {
        return posConfigMapper.selectOne(
                new LambdaQueryWrapper<PosConfig>()
                        .eq(PosConfig::getRestaurantId, restaurantId));
    }

    /**
     * 保存收银台配置
     */
    @Transactional
    public void savePosConfig(PosConfig config) {
        PosConfig existing = getPosConfig(config.getRestaurantId());

        if (existing != null) {
            config.setId(existing.getId());
            config.setUpdatedAt(LocalDateTime.now());
            posConfigMapper.updateById(config);
        } else {
            config.setCreatedAt(LocalDateTime.now());
            posConfigMapper.insert(config);
        }

        log.info("保存收银台配置: {}", config.getRestaurantId());
    }

    /**
     * 生成小票内容
     */
    public String generateReceipt(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            return null;
        }

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getOrderId, orderId));

        StringBuilder sb = new StringBuilder();
        sb.append("================================\n");
        sb.append("          餐厅小票\n");
        sb.append("================================\n\n");
        sb.append("订单号: ").append(order.getOrderNo()).append("\n");
        sb.append("桌号: ").append(order.getTableId()).append("号桌\n");
        sb.append("时间: ").append(order.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append("\n");
        sb.append("--------------------------------\n");

        // 菜品明细
        for (OrderItem item : items) {
            sb.append(item.getDishName());
            if (item.getSpec() != null && !item.getSpec().isEmpty()) {
                sb.append("(").append(item.getSpec()).append(")");
            }
            sb.append("\n");
            sb.append("  x").append(item.getQuantity());
            sb.append("  ¥").append(item.getSubtotal()).append("\n");
        }

        sb.append("--------------------------------\n");
        sb.append("合计: ¥").append(order.getTotalAmount()).append("\n");
        sb.append("菜品数: ").append(order.getItemCount()).append("件\n");

        if (order.getRemark() != null && !order.getRemark().isEmpty()) {
            sb.append("\n备注: ").append(order.getRemark()).append("\n");
        }

        sb.append("\n================================\n");
        sb.append("      感谢惠顾，欢迎再来！\n");
        sb.append("================================\n");

        return sb.toString();
    }

    /**
     * 打印小票（预留）
     */
    public boolean printReceipt(Long restaurantId, Long orderId) {
        PosConfig config = getPosConfig(restaurantId);
        if (config == null || config.getPrinterType() == null) {
            log.warn("未配置打印机");
            return false;
        }

        String receipt = generateReceipt(orderId);
        if (receipt == null) {
            return false;
        }

        // TODO: 根据打印机类型调用打印
        switch (config.getPrinterType()) {
            case "usb":
                printUsb(config.getPrinterAddress(), receipt);
                break;
            case "network":
                printNetwork(config.getPrinterAddress(), receipt);
                break;
            case "bluetooth":
                printBluetooth(config.getPrinterAddress(), receipt);
                break;
        }

        log.info("小票已打印: {}", orderId);
        return true;
    }

    /**
     * USB打印（预留）
     */
    private void printUsb(String address, String content) {
        // TODO: 实现USB打印
        log.info("USB打印: {}", address);
    }

    /**
     * 网络打印（预留）
     */
    private void printNetwork(String address, String content) {
        // TODO: 实现网络打印
        log.info("网络打印: {}", address);
    }

    /**
     * 蓝牙打印（预留）
     */
    private void printBluetooth(String address, String content) {
        // TODO: 实现蓝牙打印
        log.info("蓝牙打印: {}", address);
    }

    /**
     * 打开钱箱（预留）
     */
    public boolean openCashDrawer(Long restaurantId) {
        PosConfig config = getPosConfig(restaurantId);
        if (config == null || config.getCashDrawer() != 1) {
            log.warn("未配置钱箱");
            return false;
        }

        // TODO: 发送钱箱打开指令
        log.info("钱箱已打开: {}", restaurantId);
        return true;
    }
}
