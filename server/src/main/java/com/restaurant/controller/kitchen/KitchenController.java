package com.restaurant.controller.kitchen;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.Order;
import com.restaurant.entity.OrderItem;
import com.restaurant.mapper.OrderItemMapper;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.service.OrderService;
import com.restaurant.websocket.OrderNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/kitchen")
@RequiredArgsConstructor
public class KitchenController {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderNotificationService notificationService;
    private final OrderService orderService;

    /**
     * 获取待出餐订单列表
     */
    @GetMapping("/orders")
    public Result<?> getOrders(@RequestParam Long restaurantId,
                               @RequestParam(required = false) Integer status) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getRestaurantId, restaurantId)
                .in(status == null, Order::getStatus, 1, 2, 3)
                .eq(status != null, Order::getStatus, status)
                .orderByAsc(Order::getCreatedAt);
        List<Order> orders = orderMapper.selectList(wrapper);

        List<Map<String, Object>> result = new ArrayList<>();
        for (Order order : orders) {
            List<OrderItem> items = orderItemMapper.selectList(
                    new LambdaQueryWrapper<OrderItem>()
                            .eq(OrderItem::getOrderId, order.getId())
                            .in(OrderItem::getStatus, 0, 1));

            Map<String, Object> orderData = new LinkedHashMap<>();
            orderData.put("id", order.getId());
            orderData.put("orderNo", order.getOrderNo());
            orderData.put("tableId", order.getTableId());
            orderData.put("status", order.getStatus());
            orderData.put("remark", order.getRemark());
            orderData.put("urgeCount", order.getUrgeCount() != null ? order.getUrgeCount() : 0);
            orderData.put("lastUrgeTime", order.getLastUrgeTime());
            orderData.put("called", order.getCalled() != null ? order.getCalled() : 0);
            orderData.put("createdAt", order.getCreatedAt());
            orderData.put("items", items);
            result.add(orderData);
        }

        return Result.ok(result);
    }

    /**
     * 标记某道菜制作完成
     */
    @PutMapping("/order-item/{id}/done")
    public Result<?> markItemDone(@PathVariable Long id) {
        OrderItem item = orderItemMapper.selectById(id);
        if (item == null) throw new BusinessException("订单项不存在");
        item.setStatus(2);
        orderItemMapper.updateById(item);

        // 检查该订单是否所有菜品都出餐了
        List<OrderItem> remaining = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getOrderId, item.getOrderId())
                        .ne(OrderItem::getStatus, 2));

        if (remaining.isEmpty()) {
            Order order = orderMapper.selectById(item.getOrderId());
            if (order != null) {
                order.setStatus(3);
                orderMapper.updateById(order);
                notificationService.notifyCustomer(order.getOrderNo(),
                        Map.of("type", "STATUS_CHANGE", "status", 3, "statusText", "已出餐"));
            }
        }

        return Result.ok();
    }

    /**
     * 标记某道菜开始制作
     */
    @PutMapping("/order-item/{id}/cooking")
    public Result<?> markItemCooking(@PathVariable Long id) {
        OrderItem item = orderItemMapper.selectById(id);
        if (item == null) throw new BusinessException("订单项不存在");
        item.setStatus(1);
        orderItemMapper.updateById(item);
        return Result.ok();
    }

    /**
     * 叫号通知
     */
    @PutMapping("/order/{orderNo}/call")
    public Result<?> callOrder(@PathVariable String orderNo) {
        Map<String, Object> result = orderService.callOrder(orderNo);
        return Result.ok(result);
    }
}
