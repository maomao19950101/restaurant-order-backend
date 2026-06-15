package com.restaurant.controller.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import com.restaurant.service.OrderService;
import com.restaurant.service.SharedCartService;
import com.restaurant.websocket.OrderNotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/customer/order")
@RequiredArgsConstructor
public class CustomerOrderController {

    private final OrderService orderService;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final DiningTableMapper tableMapper;
    private final OrderNotificationService notificationService;
    private final StringRedisTemplate redisTemplate;

    private static final String URGE_COUNT_KEY = "order:urge:count:";
    private static final String URGE_TIME_KEY = "order:urge:time:";

    @Data
    public static class CreateOrderRequest {
        @NotNull(message = "餐厅ID不能为空")
        private Long restaurantId;
        private Long tableId;
        @NotEmpty(message = "用户标识不能为空")
        private String openid;
        private String remark;
        @NotEmpty(message = "订单项不能为空")
        private List<OrderService.OrderItemReq> items;
        private Integer orderType;
        private Long addressId;
    }

    @Data
    public static class SharedOrderRequest {
        @NotNull(message = "餐厅ID不能为空")
        private Long restaurantId;
        @NotNull(message = "桌台ID不能为空")
        private Long tableId;
        @NotEmpty(message = "成员标识不能为空")
        private String memberId;
        private String remark;
    }

    @PostMapping
    public Result<?> createOrder(@Valid @RequestBody CreateOrderRequest req) {
        Map<String, Object> result = orderService.createOrder(
                req.getRestaurantId(), req.getTableId(), req.getOpenid(),
                req.getRemark(), req.getItems(), req.getOrderType(), req.getAddressId());
        return Result.ok(result);
    }

    @PostMapping("/shared")
    public Result<?> createOrderFromSharedCart(@Valid @RequestBody SharedOrderRequest req) {
        Map<String, Object> result = orderService.createOrderFromSharedCart(
                req.getRestaurantId(), req.getTableId(), req.getMemberId(), req.getRemark());
        return Result.ok(result);
    }

    @GetMapping("/{orderNo}")
    public Result<?> getOrder(@PathVariable String orderNo) {
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) throw new BusinessException("订单不存在");

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));
        DiningTable table = order.getTableId() != null ? tableMapper.selectById(order.getTableId()) : null;

        int urgeCount = getUrgeCount(orderNo);
        String lastUrgeTime = redisTemplate.opsForValue().get(URGE_TIME_KEY + orderNo);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", order.getOrderNo());
        result.put("tableNo", table != null ? table.getTableNo() : "");
        result.put("totalAmount", order.getTotalAmount());
        result.put("deliveryFee", order.getDeliveryFee());
        result.put("orderType", order.getOrderType());
        result.put("pickupCode", order.getPickupCode());
        result.put("status", order.getStatus());
        result.put("statusText", getStatusText(order.getStatus()));
        result.put("remark", order.getRemark());
        result.put("paid", order.getPaid());
        result.put("itemCount", order.getItemCount());
        result.put("createdAt", order.getCreatedAt());
        result.put("createTime", order.getCreatedAt());
        result.put("urgeCount", urgeCount);
        result.put("lastUrgeTime", lastUrgeTime);
        result.put("items", items);
        return Result.ok(result);
    }

    @GetMapping("/list")
    public Result<?> getOrderList(@RequestParam String openid,
                                   @RequestParam(defaultValue = "1") int page,
                                   @RequestParam(defaultValue = "10") int size) {
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getOpenid, openid)
                        .orderByDesc(Order::getCreatedAt)
                        .last("LIMIT " + size + " OFFSET " + (page - 1) * size));
        for (Order order : orders) {
            List<OrderItem> items = orderItemMapper.selectList(
                    new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));
            order.setItems(items);
            order.setUrgeCount(getUrgeCount(order.getOrderNo()));
            String lastTime = redisTemplate.opsForValue().get(URGE_TIME_KEY + order.getOrderNo());
            if (lastTime != null) {
                order.setLastUrgeTime(LocalDateTime.parse(lastTime, DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            }
        }
        return Result.ok(orders);
    }

    @PostMapping("/urge")
    public Result<?> urgeOrder(@RequestBody Map<String, String> req) {
        String orderNo = req.get("orderNo");
        if (orderNo == null || orderNo.isEmpty()) {
            throw new BusinessException("订单号不能为空");
        }
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        Long count = redisTemplate.opsForValue().increment(URGE_COUNT_KEY + orderNo);
        if (count == 1) {
            redisTemplate.expire(URGE_COUNT_KEY + orderNo, 24, TimeUnit.HOURS);
        }
        LocalDateTime now = LocalDateTime.now();
        redisTemplate.opsForValue().set(URGE_TIME_KEY + orderNo,
                now.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME), 24, TimeUnit.HOURS);

        DiningTable table = order.getTableId() != null ? tableMapper.selectById(order.getTableId()) : null;
        String tableNo = table != null ? table.getTableNo() : (order.getPickupCode() != null ? "自取" : "");

        notificationService.notifyKitchen(order.getRestaurantId(), Map.of(
                "type", "URGE_ORDER",
                "orderNo", orderNo,
                "tableNo", tableNo,
                "urgeCount", count.intValue()
        ));

        notificationService.notifyAdmin(Map.of(
                "type", "URGE_ORDER",
                "orderNo", orderNo,
                "tableNo", tableNo,
                "urgeCount", count.intValue()
        ));

        return Result.ok(Map.of("urgeCount", count.intValue(), "lastUrgeTime", now));
    }

    @PostMapping("/add-items")
    public Result<?> addItemsToOrder(@RequestBody Map<String, Object> req) {
        String orderNo = (String) req.get("orderNo");
        if (orderNo == null || orderNo.isEmpty()) {
            throw new BusinessException("订单号不能为空");
        }

        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> itemsList = (List<Map<String, Object>>) req.get("items");
        if (itemsList == null || itemsList.isEmpty()) {
            throw new BusinessException("加菜列表不能为空");
        }

        orderService.addItemsToOrder(order, itemsList);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("needPayment", false);
        return Result.ok(result);
    }

    private int getUrgeCount(String orderNo) {
        String val = redisTemplate.opsForValue().get(URGE_COUNT_KEY + orderNo);
        return val != null ? Integer.parseInt(val) : 0;
    }

    private String getStatusText(int status) {
        return switch (status) {
            case -1 -> "待支付";
            case 0 -> "待接单";
            case 1 -> "已接单";
            case 2 -> "制作中";
            case 3 -> "已出餐";
            case 4 -> "已完成";
            case 5 -> "已取消";
            default -> "未知";
        };
    }
}
