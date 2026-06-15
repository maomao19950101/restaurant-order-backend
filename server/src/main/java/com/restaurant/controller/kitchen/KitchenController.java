package com.restaurant.controller.kitchen;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.Order;
import com.restaurant.entity.OrderItem;
import com.restaurant.mapper.OrderItemMapper;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.websocket.OrderNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;

import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/kitchen")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('KITCHEN', 'ADMIN', 'MANAGER', 'SUPER_ADMIN')")
public class KitchenController {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderNotificationService notificationService;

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
                            .eq(OrderItem::getOrderId, order.getId()));

            Map<String, Object> orderData = new LinkedHashMap<>();
            orderData.put("id", order.getId());
            orderData.put("orderNo", order.getOrderNo());
            orderData.put("tableId", order.getTableId());
            orderData.put("status", order.getStatus());
            orderData.put("remark", order.getRemark());
            orderData.put("createdAt", order.getCreatedAt());
            orderData.put("items", items);
            result.add(orderData);
        }

        return Result.ok(result);
    }

    /**
     * 标记整个订单制作完成
     */
    @PutMapping("/order/{id}/done")
    public Result<?> markOrderDone(@PathVariable Long id) {
        Order order = orderMapper.selectById(id);
        if (order == null) throw new BusinessException("订单不存在");

        order.setStatus(3);
        orderMapper.updateById(order);

        OrderItem updateItem = new OrderItem();
        updateItem.setStatus(2);
        orderItemMapper.update(updateItem, new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, id));

        notificationService.notifyCustomer(order.getOrderNo(),
                Map.of("type", "STATUS_CHANGE", "status", 3, "statusText", "已出餐"));

        return Result.ok();
    }

    /**
     * 标记整个订单开始制作
     */
    @PutMapping("/order/{id}/cooking")
    public Result<?> markOrderCooking(@PathVariable Long id) {
        Order order = orderMapper.selectById(id);
        if (order == null) throw new BusinessException("订单不存在");

        order.setStatus(2);
        orderMapper.updateById(order);

        OrderItem updateItem = new OrderItem();
        updateItem.setStatus(1);
        orderItemMapper.update(updateItem, new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, id)
                .eq(OrderItem::getStatus, 0));

        notificationService.notifyCustomer(order.getOrderNo(),
                Map.of("type", "STATUS_CHANGE", "status", 2, "statusText", "制作中"));

        return Result.ok();
    }

    /**
     * 叫号通知
     */
    @PutMapping("/order/{orderNo}/call")
    public Result<?> callOrder(@PathVariable String orderNo) {
        Order order = orderMapper.selectOne(new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) throw new BusinessException("订单不存在");

        notificationService.notifyCustomer(orderNo,
                Map.of("type", "CALL_ORDER", "message", "您的餐品已准备好，请取餐"));

        return Result.ok();
    }
}
