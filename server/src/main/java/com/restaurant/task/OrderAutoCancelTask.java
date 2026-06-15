package com.restaurant.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.entity.DiningTable;
import com.restaurant.entity.Order;
import com.restaurant.entity.OrderItem;
import com.restaurant.entity.Dish;
import com.restaurant.mapper.*;
import com.restaurant.websocket.OrderNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderAutoCancelTask {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final DishMapper dishMapper;
    private final DiningTableMapper tableMapper;
    private final PaymentMapper paymentMapper;
    private final OrderNotificationService notificationService;

    private static final int AUTO_CANCEL_MINUTES = 15;

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void autoCancelUnpaidOrders() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(AUTO_CANCEL_MINUTES);

        List<Order> unpaidOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getStatus, -1)
                        .eq(Order::getPaid, 0)
                        .lt(Order::getCreatedAt, deadline));

        if (unpaidOrders.isEmpty()) return;

        log.info("Auto-cancel {} unpaid orders older than {} minutes", unpaidOrders.size(), AUTO_CANCEL_MINUTES);

        for (Order order : unpaidOrders) {
            cancelOrder(order);
        }
    }

    private void cancelOrder(Order order) {
        order.setStatus(5);
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));

        for (OrderItem item : items) {
            if (item.getDishId() != null) {
                Dish dish = dishMapper.selectById(item.getDishId());
                if (dish != null && dish.getStock() >= 0) {
                    dish.setStock(dish.getStock() + item.getQuantity());
                    dish.setSales(Math.max(0, dish.getSales() - item.getQuantity()));
                    dishMapper.updateById(dish);
                }
            }
        }

        if (order.getTableId() != null) {
            DiningTable table = tableMapper.selectById(order.getTableId());
            if (table != null && table.getStatus() == 1) {
                table.setStatus(0);
                tableMapper.updateById(table);
            }
        }

        notificationService.notifyCustomer(order.getOrderNo(), Map.of(
                "type", "STATUS_CHANGE",
                "status", 5,
                "reason", "超时未支付，系统自动取消"));

        log.info("Auto-cancelled order: {}", order.getOrderNo());
    }
}
