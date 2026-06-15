package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import com.restaurant.service.RefundService;
import com.restaurant.websocket.OrderNotificationService;
import com.restaurant.wechat.WechatNotifyService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/admin/order")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPER_ADMIN')")
public class AdminOrderController {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final DiningTableMapper tableMapper;
    private final DishMapper dishMapper;
    private final OrderNotificationService notificationService;
    private final RefundService refundService;
    private final WechatNotifyService wechatNotifyService;

    @GetMapping
    public Result<?> list(@RequestParam Long restaurantId,
                          @RequestParam(required = false) Integer status,
                          @RequestParam(defaultValue = "1") int page,
                          @RequestParam(defaultValue = "20") int size) {
        Page<Order> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getRestaurantId, restaurantId)
                .orderByDesc(Order::getCreatedAt);
        if (status != null) wrapper.eq(Order::getStatus, status);
        Page<Order> result = orderMapper.selectPage(pageParam, wrapper);
        return Result.ok(Map.of(
                "records", result.getRecords(),
                "total", result.getTotal(),
                "pages", result.getPages()));
    }

    @GetMapping("/{id}")
    public Result<?> detail(@PathVariable Long id) {
        Order order = orderMapper.selectById(id);
        if (order == null) throw new BusinessException("订单不存在");
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, id));
        DiningTable table = order.getTableId() != null ? tableMapper.selectById(order.getTableId()) : null;
        return Result.ok(Map.of("order", order, "items", items, "table", table != null ? table : new DiningTable()));
    }

    @PutMapping("/{id}/accept")
    public Result<?> accept(@PathVariable Long id) {
        Order order = orderMapper.selectById(id);
        if (order == null || order.getStatus() != 0) throw new BusinessException("订单状态异常");
        order.setStatus(1);
        orderMapper.updateById(order);
        notificationService.notifyCustomer(order.getOrderNo(),
                Map.of("type", "STATUS_CHANGE", "status", 1, "statusText", "已接单"));
        wechatNotifyService.sendOrderStatusNotify(order.getOpenid(), order.getOrderNo(), "商家已接单", order.getTotalAmount().toString());
        return Result.ok();
    }

    @PutMapping("/{id}/cooking")
    public Result<?> cooking(@PathVariable Long id) {
        Order order = orderMapper.selectById(id);
        if (order == null || order.getStatus() != 1) throw new BusinessException("订单状态异常");
        order.setStatus(2);
        orderMapper.updateById(order);
        notificationService.notifyCustomer(order.getOrderNo(),
                Map.of("type", "STATUS_CHANGE", "status", 2, "statusText", "制作中"));
        wechatNotifyService.sendOrderStatusNotify(order.getOpenid(), order.getOrderNo(), "菜品制作中", order.getTotalAmount().toString());
        return Result.ok();
    }

    @PutMapping("/{id}/complete")
    public Result<?> complete(@PathVariable Long id) {
        Order order = orderMapper.selectById(id);
        if (order == null || (order.getStatus() != 1 && order.getStatus() != 2))
            throw new BusinessException("订单状态异常");
        order.setStatus(3);
        orderMapper.updateById(order);

        OrderItem updateItem = new OrderItem();
        updateItem.setStatus(2);
        orderItemMapper.update(updateItem,
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, id));

        notificationService.notifyCustomer(order.getOrderNo(),
                Map.of("type", "STATUS_CHANGE", "status", 3, "statusText", "已出餐"));
        return Result.ok();
    }

    @PutMapping("/{id}/finish")
    public Result<?> finish(@PathVariable Long id) {
        Order order = orderMapper.selectById(id);
        if (order == null) throw new BusinessException("订单不存在");
        order.setStatus(4);
        orderMapper.updateById(order);

        if (order.getTableId() != null) {
            DiningTable table = tableMapper.selectById(order.getTableId());
            if (table != null) {
                table.setStatus(2);
                tableMapper.updateById(table);
            }
        }
        return Result.ok();
    }

    @PutMapping("/{id}/cancel")
    public Result<?> cancel(@PathVariable Long id) {
        Order order = orderMapper.selectById(id);
        if (order == null) throw new BusinessException("订单不存在");
        if (order.getStatus() != 0) throw new BusinessException("只能取消待接单订单");

        order.setStatus(5);
        order.setUpdatedAt(new java.util.Date().toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime());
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
            if (table != null) {
                table.setStatus(0);
                tableMapper.updateById(table);
            }
        }

        notificationService.notifyCustomer(order.getOrderNo(),
                Map.of("type", "STATUS_CHANGE", "status", 5, "statusText", "已取消"));
        return Result.ok();
    }

    @Data
    public static class RefundRequest {
        private String reason;
        private Boolean fullRefund;
    }

    @PostMapping("/{id}/refund")
    public Result<?> refund(@PathVariable Long id, @RequestBody RefundRequest req) {
        boolean fullRefund = req.getFullRefund() != null && req.getFullRefund();
        String reason = req.getReason() != null ? req.getReason() : "商家退款";
        Map<String, Object> result = refundService.refundOrder(id, reason, fullRefund);
        return Result.ok(result);
    }

    @GetMapping("/stats")
    public Result<?> stats(@RequestParam Long restaurantId) {
        List<Order> todayOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ne(Order::getStatus, 5)
                        .apply("DATE(created_at) = CURDATE()"));

        java.math.BigDecimal todayRevenue = todayOrders.stream()
                .map(Order::getTotalAmount)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);

        long todayCount = todayOrders.size();
        long completedCount = todayOrders.stream().filter(o -> o.getStatus() == 4).count();

        return Result.ok(Map.of(
                "todayRevenue", todayRevenue,
                "todayOrderCount", todayCount,
                "completedCount", completedCount,
                "pendingCount", todayCount - completedCount));
    }
}
