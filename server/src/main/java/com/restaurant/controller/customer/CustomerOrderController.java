package com.restaurant.controller.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import com.restaurant.service.SharedCartService;
import com.restaurant.websocket.OrderNotificationService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

@RestController
@RequestMapping("/api/customer/order")
@RequiredArgsConstructor
public class CustomerOrderController {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final DishMapper dishMapper;
    private final DishSpecMapper dishSpecMapper;
    private final DiningTableMapper tableMapper;
    private final PaymentMapper paymentMapper;
    private final OrderNotificationService notificationService;
    private final SharedCartService sharedCartService;

    private final Map<String, Integer> urgeCounter = new ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> lastUrgeTimes = new ConcurrentHashMap<>();

    @Data
    public static class CreateOrderRequest {
        private Long restaurantId;
        private Long tableId;
        private String openid;
        private String remark;
        private List<OrderItemReq> items;
    }

    @Data
    public static class OrderItemReq {
        private Long dishId;
        private Integer quantity;
        private List<Long> specIds;
        private String remark;
    }

    /**
     * 从共享购物车下单（多人协同）
     */
    @Data
    public static class SharedOrderRequest {
        private Long restaurantId;
        private Long tableId;
        private String memberId;
        private String remark;
    }

    @PostMapping("/shared")
    @Transactional
    public Result<?> createOrderFromSharedCart(@RequestBody SharedOrderRequest req) {
        // 获取共享购物车
        Map<String, Object> cart = sharedCartService.getAllItems(req.getRestaurantId(), req.getTableId());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) cart.get("items");
        
        if (items == null || items.isEmpty()) {
            throw new BusinessException("购物车为空，请先添加菜品");
        }

        DiningTable table = tableMapper.selectById(req.getTableId());
        if (table == null || !table.getRestaurantId().equals(req.getRestaurantId())) {
            throw new BusinessException("桌台不存在");
        }

        String orderNo = generateOrderNo();
        BigDecimal totalAmount = BigDecimal.ZERO;
        int itemCount = 0;
        List<OrderItem> orderItems = new ArrayList<>();

        for (Map<String, Object> itemReq : items) {
            Long dishId = Long.valueOf(itemReq.get("dishId").toString());
            int quantity = ((Number) itemReq.get("quantity")).intValue();
            
            Dish dish = dishMapper.selectById(dishId);
            if (dish == null || dish.getStatus() != 1) {
                throw new BusinessException("菜品【" + (dish != null ? dish.getName() : dishId) + "】已下架");
            }
            if (dish.getStock() >= 0 && dish.getStock() < quantity) {
                throw new BusinessException("菜品【" + dish.getName() + "】库存不足");
            }

            BigDecimal unitPrice = BigDecimal.valueOf(((Number) itemReq.get("price")).doubleValue());
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
            totalAmount = totalAmount.add(subtotal);
            itemCount += quantity;

            OrderItem orderItem = new OrderItem();
            orderItem.setDishId(dishId);
            orderItem.setDishName((String) itemReq.get("name"));
            orderItem.setDishImage(dish.getImage());
            orderItem.setSpec((String) itemReq.getOrDefault("specs", ""));
            orderItem.setPrice(unitPrice);
            orderItem.setQuantity(quantity);
            orderItem.setSubtotal(subtotal);
            orderItem.setRemark((String) itemReq.getOrDefault("remark", ""));
            orderItem.setStatus(0);
            orderItems.add(orderItem);

            if (dish.getStock() >= 0) {
                dish.setStock(dish.getStock() - quantity);
            }
            dish.setSales(dish.getSales() + quantity);
            dishMapper.updateById(dish);
        }

        Order order = new Order();
        order.setOrderNo(orderNo);
        order.setRestaurantId(req.getRestaurantId());
        order.setTableId(req.getTableId());
        order.setOpenid(req.getMemberId());
        order.setTotalAmount(totalAmount);
        order.setStatus(-1); // -1 待支付
        order.setRemark(req.getRemark());
        order.setPaid(0);
        order.setItemCount(itemCount);
        orderMapper.insert(order);

        for (OrderItem item : orderItems) {
            item.setOrderId(order.getId());
            orderItemMapper.insert(item);
        }

        table.setStatus(1);
        tableMapper.updateById(table);

        Payment payment = new Payment();
        payment.setOrderId(order.getId());
        payment.setAmount(totalAmount);
        payment.setPaymentMethod("wechat");
        payment.setStatus(0);
        paymentMapper.insert(payment);

        // 清空共享购物车
        sharedCartService.clearCart(req.getRestaurantId(), req.getTableId());

        // 通知同桌所有人订单已提交（待支付）
        notificationService.notifyTableCart(req.getRestaurantId(), req.getTableId(),
                Map.of("type", "ORDER_SUBMITTED", "orderNo", orderNo, "memberId", req.getMemberId(),
                       "totalAmount", totalAmount, "itemCount", itemCount));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("totalAmount", totalAmount);
        result.put("status", order.getStatus());
        result.put("needPayment", true);
        return Result.ok(result);
    }

    @PostMapping
    @Transactional
    public Result<?> createOrder(@RequestBody CreateOrderRequest req) {
        if (req.getItems() == null || req.getItems().isEmpty()) {
            throw new BusinessException("请选择菜品");
        }

        DiningTable table = tableMapper.selectById(req.getTableId());
        if (table == null || !table.getRestaurantId().equals(req.getRestaurantId())) {
            throw new BusinessException("桌台不存在");
        }

        String orderNo = generateOrderNo();
        BigDecimal totalAmount = BigDecimal.ZERO;
        int itemCount = 0;
        List<OrderItem> orderItems = new ArrayList<>();

        for (OrderItemReq itemReq : req.getItems()) {
            Dish dish = dishMapper.selectById(itemReq.getDishId());
            if (dish == null || dish.getStatus() != 1) {
                throw new BusinessException("菜品【" + (dish != null ? dish.getName() : itemReq.getDishId()) + "】已下架");
            }
            if (dish.getStock() >= 0 && dish.getStock() < itemReq.getQuantity()) {
                throw new BusinessException("菜品【" + dish.getName() + "】库存不足");
            }

            BigDecimal specPriceDiff = BigDecimal.ZERO;
            StringBuilder specDesc = new StringBuilder();
            if (itemReq.getSpecIds() != null) {
                for (Long specId : itemReq.getSpecIds()) {
                    DishSpec spec = dishSpecMapper.selectById(specId);
                    if (spec != null) {
                        specPriceDiff = specPriceDiff.add(spec.getPriceDiff());
                        if (specDesc.length() > 0) specDesc.append("/");
                        specDesc.append(spec.getValue());
                    }
                }
            }

            BigDecimal unitPrice = dish.getPrice().add(specPriceDiff);
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            totalAmount = totalAmount.add(subtotal);
            itemCount += itemReq.getQuantity();

            OrderItem orderItem = new OrderItem();
            orderItem.setDishId(dish.getId());
            orderItem.setDishName(dish.getName());
            orderItem.setDishImage(dish.getImage());
            orderItem.setSpec(specDesc.length() > 0 ? specDesc.toString() : null);
            orderItem.setPrice(unitPrice);
            orderItem.setQuantity(itemReq.getQuantity());
            orderItem.setSubtotal(subtotal);
            orderItem.setRemark(itemReq.getRemark());
            orderItem.setStatus(0);
            orderItems.add(orderItem);

            if (dish.getStock() >= 0) {
                dish.setStock(dish.getStock() - itemReq.getQuantity());
            }
            dish.setSales(dish.getSales() + itemReq.getQuantity());
            dishMapper.updateById(dish);
        }

        Order order = new Order();
        order.setOrderNo(orderNo);
        order.setRestaurantId(req.getRestaurantId());
        order.setTableId(req.getTableId());
        order.setOpenid(req.getOpenid());
        order.setTotalAmount(totalAmount);
        order.setStatus(-1); // -1 待支付
        order.setRemark(req.getRemark());
        order.setPaid(0);
        order.setItemCount(itemCount);
        orderMapper.insert(order);

        for (OrderItem item : orderItems) {
            item.setOrderId(order.getId());
            orderItemMapper.insert(item);
        }

        table.setStatus(1);
        tableMapper.updateById(table);

        Payment payment = new Payment();
        payment.setOrderId(order.getId());
        payment.setAmount(totalAmount);
        payment.setPaymentMethod("wechat");
        payment.setStatus(0);
        paymentMapper.insert(payment);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("totalAmount", totalAmount);
        result.put("status", order.getStatus());
        result.put("needPayment", true);
        return Result.ok(result);
    }

    @GetMapping("/{orderNo}")
    public Result<?> getOrder(@PathVariable String orderNo) {
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) throw new BusinessException("订单不存在");

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));
        DiningTable table = tableMapper.selectById(order.getTableId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", order.getOrderNo());
        result.put("tableNo", table != null ? table.getTableNo() : "");
        result.put("totalAmount", order.getTotalAmount());
        result.put("status", order.getStatus());
        result.put("statusText", getStatusText(order.getStatus()));
        result.put("remark", order.getRemark());
        result.put("paid", order.getPaid());
        result.put("itemCount", order.getItemCount());
        result.put("createdAt", order.getCreatedAt());
        result.put("createTime", order.getCreatedAt());
        result.put("urgeCount", urgeCounter.getOrDefault(orderNo, 0));
        result.put("lastUrgeTime", lastUrgeTimes.get(orderNo));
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
            order.setUrgeCount(urgeCounter.getOrDefault(order.getOrderNo(), 0));
            order.setLastUrgeTime(lastUrgeTimes.get(order.getOrderNo()));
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
        int count = urgeCounter.merge(orderNo, 1, Integer::sum);
        LocalDateTime now = LocalDateTime.now();
        lastUrgeTimes.put(orderNo, now);

        DiningTable table = tableMapper.selectById(order.getTableId());
        String tableNo = table != null ? table.getTableNo() : String.valueOf(order.getTableId());

        // 通知厨房
        notificationService.notifyKitchen(order.getRestaurantId(), Map.of(
                "type", "URGE_ORDER",
                "orderNo", orderNo,
                "tableNo", tableNo,
                "tableId", order.getTableId(),
                "urgeCount", count
        ));

        // 通知商家后台
        notificationService.notifyAdmin(Map.of(
                "type", "URGE_ORDER",
                "orderNo", orderNo,
                "tableNo", tableNo,
                "tableId", order.getTableId(),
                "urgeCount", count
        ));

        return Result.ok(Map.of("urgeCount", count, "lastUrgeTime", now));
    }

    @PostMapping("/add-items")
    @Transactional
    public Result<?> addItemsToOrder(@RequestBody AddItemsRequest req) {
        String orderNo = req.getOrderNo();
        if (orderNo == null || orderNo.isEmpty()) {
            throw new BusinessException("订单号不能为空");
        }
        if (req.getItems() == null || req.getItems().isEmpty()) {
            throw new BusinessException("加菜列表不能为空");
        }

        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        BigDecimal addedAmount = BigDecimal.ZERO;
        int addedCount = 0;
        List<OrderItem> newItems = new ArrayList<>();

        for (OrderItemReq itemReq : req.getItems()) {
            Dish dish = dishMapper.selectById(itemReq.getDishId());
            if (dish == null || dish.getStatus() != 1) {
                throw new BusinessException("菜品已下架");
            }
            if (dish.getStock() >= 0 && dish.getStock() < itemReq.getQuantity()) {
                throw new BusinessException("菜品库存不足");
            }

            BigDecimal specPriceDiff = BigDecimal.ZERO;
            StringBuilder specDesc = new StringBuilder();
            if (itemReq.getSpecIds() != null) {
                for (Long specId : itemReq.getSpecIds()) {
                    DishSpec spec = dishSpecMapper.selectById(specId);
                    if (spec != null) {
                        specPriceDiff = specPriceDiff.add(spec.getPriceDiff());
                        if (specDesc.length() > 0) specDesc.append("/");
                        specDesc.append(spec.getValue());
                    }
                }
            }

            BigDecimal unitPrice = dish.getPrice().add(specPriceDiff);
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            addedAmount = addedAmount.add(subtotal);
            addedCount += itemReq.getQuantity();

            OrderItem orderItem = new OrderItem();
            orderItem.setOrderId(order.getId());
            orderItem.setDishId(dish.getId());
            orderItem.setDishName(dish.getName());
            orderItem.setDishImage(dish.getImage());
            orderItem.setSpec(specDesc.length() > 0 ? specDesc.toString() : null);
            orderItem.setPrice(unitPrice);
            orderItem.setQuantity(itemReq.getQuantity());
            orderItem.setSubtotal(subtotal);
            orderItem.setRemark(itemReq.getRemark());
            orderItem.setStatus(0); // 待制作
            newItems.add(orderItem);

            if (dish.getStock() >= 0) {
                dish.setStock(dish.getStock() - itemReq.getQuantity());
            }
            dish.setSales(dish.getSales() + itemReq.getQuantity());
            dishMapper.updateById(dish);
        }

        // 插入新增的订单项
        for (OrderItem item : newItems) {
            orderItemMapper.insert(item);
        }

        // 更新订单总额和菜品总数
        order.setTotalAmount(order.getTotalAmount().add(addedAmount));
        order.setItemCount(order.getItemCount() + addedCount);
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);

        // 更新对应Payment的金额
        Payment payment = paymentMapper.selectOne(
                new LambdaQueryWrapper<Payment>().eq(Payment::getOrderId, order.getId()));
        if (payment != null) {
            payment.setAmount(order.getTotalAmount());
            paymentMapper.updateById(payment);
        }

        // 通知厨房
        notificationService.notifyKitchen(order.getRestaurantId(), Map.of(
                "type", "NEW_ORDER",
                "order", order
        ));

        // 通知同桌/顾客
        notificationService.notifyCustomer(order.getOrderNo(), Map.of(
                "type", "STATUS_CHANGE",
                "status", order.getStatus()
        ));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("needPayment", false);
        return Result.ok(result);
    }

    @Data
    public static class AddItemsRequest {
        private String orderNo;
        private List<OrderItemReq> items;
    }

    private String generateOrderNo() {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int random = ThreadLocalRandom.current().nextInt(1000, 9999);
        return "RO" + time + random;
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
