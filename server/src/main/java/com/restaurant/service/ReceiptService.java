package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 小票服务 - 生成和打印小票
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReceiptService {

    private final ReceiptTemplateMapper templateMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final DiningTableMapper tableMapper;

    @Value("${restaurant.name:餐厅}")
    private String restaurantName;

    /**
     * 获取小票模板列表
     */
    public List<ReceiptTemplate> getTemplates(Long restaurantId) {
        return templateMapper.selectList(
                new LambdaQueryWrapper<ReceiptTemplate>()
                        .eq(ReceiptTemplate::getRestaurantId, restaurantId)
                        .eq(ReceiptTemplate::getStatus, 1));
    }

    /**
     * 获取默认模板
     */
    public ReceiptTemplate getDefaultTemplate(Long restaurantId) {
        return templateMapper.selectOne(
                new LambdaQueryWrapper<ReceiptTemplate>()
                        .eq(ReceiptTemplate::getRestaurantId, restaurantId)
                        .eq(ReceiptTemplate::getIsDefault, 1)
                        .eq(ReceiptTemplate::getStatus, 1));
    }

    /**
     * 保存模板
     */
    public ReceiptTemplate saveTemplate(ReceiptTemplate template) {
        if (template.getIsDefault() == 1) {
            // 取消其他默认模板
            List<ReceiptTemplate> defaults = templateMapper.selectList(
                    new LambdaQueryWrapper<ReceiptTemplate>()
                            .eq(ReceiptTemplate::getRestaurantId, template.getRestaurantId())
                            .eq(ReceiptTemplate::getIsDefault, 1));
            for (ReceiptTemplate t : defaults) {
                t.setIsDefault(0);
                templateMapper.updateById(t);
            }
        }

        if (template.getId() != null) {
            templateMapper.updateById(template);
        } else {
            templateMapper.insert(template);
        }
        return template;
    }

    /**
     * 生成小票内容
     */
    public String generateReceipt(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getOrderId, orderId));

        DiningTable table = tableMapper.selectById(order.getTableId());

        // 获取模板
        ReceiptTemplate template = getDefaultTemplate(order.getRestaurantId());

        StringBuilder sb = new StringBuilder();

        if (template != null) {
            // 使用模板生成
            String content = template.getContent();
            content = content.replace("{{restaurantName}}", restaurantName);
            content = content.replace("{{orderNo}}", order.getOrderNo());
            content = content.replace("{{tableNo}}", table != null ? table.getTableNo() : "");
            content = content.replace("{{totalAmount}}", order.getTotalAmount().toString());
            content = content.replace("{{itemCount}}", String.valueOf(order.getItemCount()));
            content = content.replace("{{createTime}}", order.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            content = content.replace("{{remark}}", order.getRemark() != null ? order.getRemark() : "");

            // 生成菜品列表
            StringBuilder itemLines = new StringBuilder();
            for (OrderItem item : items) {
                itemLines.append(String.format("%-12s x%-3d ¥%.2f\n",
                        truncate(item.getDishName(), 12),
                        item.getQuantity(),
                        item.getSubtotal()));
            }
            content = content.replace("{{items}}", itemLines.toString());

            return content;
        }

        // 默认模板
        sb.append("================================\n");
        sb.append("          ").append(restaurantName).append("\n");
        sb.append("================================\n\n");
        sb.append("订单号: ").append(order.getOrderNo()).append("\n");
        sb.append("桌号: ").append(table != null ? table.getTableNo() : "").append("\n");
        sb.append("时间: ").append(order.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append("\n");
        sb.append("--------------------------------\n");

        for (OrderItem item : items) {
            sb.append(String.format("%-12s x%-3d ¥%.2f\n",
                    truncate(item.getDishName(), 12),
                    item.getQuantity(),
                    item.getSubtotal()));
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

    private String truncate(String s, int len) {
        if (s == null) return "";
        return s.length() > len ? s.substring(0, len) : s;
    }
}
