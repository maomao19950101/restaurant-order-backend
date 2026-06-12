package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Constants;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import com.restaurant.websocket.OrderNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 订单服务 - 处理订单创建等核心业务逻辑
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final DishMapper dishMapper;
    private final DishSpecMapper dishSpecMapper;
    private final DiningTableMapper tableMapper;
    private final PaymentMapper paymentMapper;
    private final OrderNotificationService notificationService;
    private final SharedCartService sharedCartService;
    private final PricingService pricingService;

    /**
     * 订单项请求DTO
     */
    @lombok.Data
    public static class OrderItemReq {
        @jakarta.validation.constraints.NotNull(message = "菜品ID不能为空")
        private Long dishId;

        @jakarta.validation.constraints.NotNull(message = "数量不能为空")
        @jakarta.validation.constraints.Min(value = 1, message = "数量至少为1")
        private Integer quantity;

        private List<Long> specIds;
        private String remark;
    }

    /**
     * 创建订单（直接下单）
     */
    @Transactional
    public Map<String, Object> createOrder(Long restaurantId, Long tableId, String openid,
                                           String remark, List<OrderItemReq> items) {
        if (items == null || items.isEmpty()) {
            throw new BusinessException("请选择菜品");
        }

        // 验证桌台
        DiningTable table = validateTable(restaurantId, tableId);

        // 生成订单号
        String orderNo = generateOrderNo();
        BigDecimal totalAmount = BigDecimal.ZERO;
        int itemCount = 0;
        List<OrderItem> orderItems = new ArrayList<>();

        // 处理订单项
        for (OrderItemReq itemReq : items) {
            Dish dish = dishMapper.selectById(itemReq.getDishId());
            validateDish(dish, itemReq.getQuantity());

            // 计算规格加价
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

            // 计算价格（使用动态定价）
            BigDecimal basePrice = pricingService.getCurrentPrice(dish);
            BigDecimal unitPrice = basePrice.add(specPriceDiff);
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            totalAmount = totalAmount.add(subtotal);
            itemCount += itemReq.getQuantity();

            // 创建订单项
            OrderItem orderItem = createOrderItem(dish, itemReq, unitPrice, subtotal, specDesc.toString());
            orderItem.setStatus(Constants.ORDER_ITEM_PENDING);
            orderItems.add(orderItem);

            // 扣减库存
            updateDishStock(dish, itemReq.getQuantity());
        }

        // 创建订单（状态为待支付）
        Order order = createOrderEntity(orderNo, restaurantId, tableId, openid, remark, totalAmount, itemCount);
        order.setStatus(Constants.ORDER_UNPAID);  // 待支付状态
        orderMapper.insert(order);

        // 保存订单项
        for (OrderItem item : orderItems) {
            item.setOrderId(order.getId());
            orderItemMapper.insert(item);
        }

        // 更新桌台状态
        table.setStatus(Constants.TABLE_DINING);
        tableMapper.updateById(table);

        // 创建支付记录
        createPayment(order.getId(), totalAmount);

        // 返回结果（不通知厨房，等支付成功后再通知）
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("orderId", order.getId());
        result.put("totalAmount", totalAmount);
        result.put("status", order.getStatus());
        result.put("statusText", Constants.getOrderStatusText(order.getStatus()));
        result.put("needPayment", true);
        return result;
    }

    /**
     * 从共享购物车创建订单
     */
    @Transactional
    public Map<String, Object> createOrderFromSharedCart(Long restaurantId, Long tableId,
                                                         String memberId, String remark) {
        // 获取共享购物车
        Map<String, Object> cart = sharedCartService.getAllItems(restaurantId, tableId);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) cart.get("items");

        if (items == null || items.isEmpty()) {
            throw new BusinessException("购物车为空，请先添加菜品");
        }

        // 验证桌台
        DiningTable table = validateTable(restaurantId, tableId);

        // 生成订单号
        String orderNo = generateOrderNo();
        BigDecimal totalAmount = BigDecimal.ZERO;
        int itemCount = 0;
        List<OrderItem> orderItems = new ArrayList<>();

        // 处理购物车项
        for (Map<String, Object> itemReq : items) {
            Long dishId = Long.valueOf(itemReq.get("dishId").toString());
            int quantity = ((Number) itemReq.get("quantity")).intValue();

            Dish dish = dishMapper.selectById(dishId);
            validateDish(dish, quantity);

            // 计算价格
            BigDecimal unitPrice = BigDecimal.valueOf(((Number) itemReq.get("price")).doubleValue());
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
            totalAmount = totalAmount.add(subtotal);
            itemCount += quantity;

            // 创建订单项
            OrderItem orderItem = new OrderItem();
            orderItem.setDishId(dishId);
            orderItem.setDishName((String) itemReq.get("name"));
            orderItem.setDishImage(dish.getImage());
            orderItem.setSpec((String) itemReq.getOrDefault("specs", ""));
            orderItem.setPrice(unitPrice);
            orderItem.setQuantity(quantity);
            orderItem.setSubtotal(subtotal);
            orderItem.setRemark((String) itemReq.getOrDefault("remark", ""));
            orderItem.setStatus(Constants.ORDER_ITEM_PENDING);
            orderItems.add(orderItem);

            // 扣减库存
            updateDishStock(dish, quantity);
        }

        // 创建订单（状态为待支付）
        Order order = createOrderEntity(orderNo, restaurantId, tableId, memberId, remark, totalAmount, itemCount);
        order.setStatus(Constants.ORDER_UNPAID);  // 待支付状态
        orderMapper.insert(order);

        // 保存订单项
        for (OrderItem item : orderItems) {
            item.setOrderId(order.getId());
            orderItemMapper.insert(item);
        }

        // 更新桌台状态
        table.setStatus(Constants.TABLE_DINING);
        tableMapper.updateById(table);

        // 创建支付记录
        createPayment(order.getId(), totalAmount);

        // 清空共享购物车
        sharedCartService.clearCart(restaurantId, tableId);

        // 通知同桌所有人订单已提交（不通知厨房，等支付成功后再通知）
        notificationService.notifyTableCart(restaurantId, tableId,
                Map.of("type", "ORDER_SUBMITTED", "orderNo", orderNo, "memberId", memberId,
                        "totalAmount", totalAmount, "itemCount", itemCount));

        // 返回结果
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("orderId", order.getId());
        result.put("totalAmount", totalAmount);
        result.put("status", order.getStatus());
        result.put("statusText", Constants.getOrderStatusText(order.getStatus()));
        result.put("needPayment", true);
        return result;
    }

    /**
     * 获取订单详情
     */
    public Map<String, Object> getOrderDetail(String orderNo) {
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));
        DiningTable table = tableMapper.selectById(order.getTableId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderId", order.getId());
        result.put("orderNo", order.getOrderNo());
        result.put("tableNo", table != null ? table.getTableNo() : "");
        result.put("tableId", order.getTableId());
        result.put("totalAmount", order.getTotalAmount());
        result.put("status", order.getStatus());
        result.put("statusText", getStatusText(order.getStatus()));
        result.put("remark", order.getRemark());
        result.put("paid", order.getPaid());
        result.put("itemCount", order.getItemCount());
        result.put("urgeCount", order.getUrgeCount() != null ? order.getUrgeCount() : 0);
        result.put("lastUrgeTime", order.getLastUrgeTime());
        result.put("called", order.getCalled() != null ? order.getCalled() : 0);
        result.put("calledAt", order.getCalledAt());
        result.put("createdAt", order.getCreatedAt());
        result.put("items", items);
        return result;
    }

    /**
     * 催单
     */
    @Transactional
    public Map<String, Object> urgeOrder(String orderNo) {
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        // 检查订单状态
        if (order.getStatus() < Constants.ORDER_PENDING || order.getStatus() > Constants.ORDER_SERVED) {
            throw new BusinessException("当前订单状态不支持催单");
        }

        // 检查催单频率（1分钟内只能催一次）
        if (order.getLastUrgeTime() != null) {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime lastUrge = order.getLastUrgeTime();
            if (now.isBefore(lastUrge.plusMinutes(1))) {
                throw new BusinessException("请勿频繁催单，1分钟后再试");
            }
        }

        // 更新催单次数
        int urgeCount = (order.getUrgeCount() != null ? order.getUrgeCount() : 0) + 1;
        order.setUrgeCount(urgeCount);
        order.setLastUrgeTime(LocalDateTime.now());
        orderMapper.updateById(order);

        // 通知厨房有催单
        notificationService.notifyUrgeOrder(order);

        log.info("订单 {} 催单，第 {} 次", orderNo, urgeCount);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("urgeCount", urgeCount);
        result.put("lastUrgeTime", order.getLastUrgeTime());
        return result;
    }

    /**
     * 叫号通知
     */
    @Transactional
    public Map<String, Object> callOrder(String orderNo) {
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        // 检查订单状态（只有已出餐才能叫号）
        if (order.getStatus() != Constants.ORDER_SERVED) {
            throw new BusinessException("只有已出餐的订单才能叫号");
        }

        // 更新叫号状态
        order.setCalled(1);
        order.setCalledAt(LocalDateTime.now());
        orderMapper.updateById(order);

        // 通知用户
        notificationService.notifyCallOrder(order);

        log.info("订单 {} 已叫号", orderNo);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("called", 1);
        result.put("calledAt", order.getCalledAt());
        return result;
    }

    /**
     * 获取用户订单列表
     */
    public List<Order> getOrderList(String openid, int page, int size) {
        return orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getOpenid, openid)
                        .orderByDesc(Order::getCreatedAt)
                        .last("LIMIT " + size + " OFFSET " + (page - 1) * size));
    }

    /**
     * 加菜（向已有订单添加菜品）
     */
    @Transactional
    public Map<String, Object> addItemsToOrder(String orderNo, List<OrderItemReq> newItems) {
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        // 只有待接单、已接单、制作中的订单可以加菜
        if (order.getStatus() < Constants.ORDER_PENDING || order.getStatus() > Constants.ORDER_COOKING) {
            throw new BusinessException("当前订单状态不支持加菜");
        }

        BigDecimal addedAmount = BigDecimal.ZERO;
        int addedCount = 0;

        for (OrderItemReq itemReq : newItems) {
            Dish dish = dishMapper.selectById(itemReq.getDishId());
            if (dish == null || dish.getStatus() != Constants.DISH_ON) {
                throw new BusinessException("菜品不可用");
            }

            BigDecimal basePrice = pricingService.getCurrentPrice(dish);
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

            BigDecimal unitPrice = basePrice.add(specPriceDiff);
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));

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
            orderItem.setStatus(Constants.ORDER_ITEM_PENDING);
            orderItemMapper.insert(orderItem);

            updateDishStock(dish, itemReq.getQuantity());

            addedAmount = addedAmount.add(subtotal);
            addedCount += itemReq.getQuantity();
        }

        order.setTotalAmount(order.getTotalAmount().add(addedAmount));
        order.setItemCount(order.getItemCount() + addedCount);
        orderMapper.updateById(order);

        notificationService.notifyKitchen(order.getRestaurantId(),
                Map.of("type", "ORDER_UPDATED", "orderNo", orderNo, "action", "ITEMS_ADDED"));

        log.info("订单 {} 加菜成功，新增金额: {}", orderNo, addedAmount);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("addedAmount", addedAmount);
        result.put("addedCount", addedCount);
        result.put("newTotalAmount", order.getTotalAmount());
        return result;
    }

    // ========== 私有辅助方法 ==========

    private DiningTable validateTable(Long restaurantId, Long tableId) {
        DiningTable table = tableMapper.selectById(tableId);
        if (table == null || !table.getRestaurantId().equals(restaurantId)) {
            throw new BusinessException("桌台不存在");
        }
        return table;
    }

    private void validateDish(Dish dish, int quantity) {
        if (dish == null || dish.getStatus() != Constants.DISH_ON) {
            throw new BusinessException("菜品【" + (dish != null ? dish.getName() : "未知") + "】已下架");
        }
        if (dish.getStock() >= 0 && dish.getStock() < quantity) {
            throw new BusinessException("菜品【" + dish.getName() + "】库存不足");
        }
    }

    private OrderItem createOrderItem(Dish dish, OrderItemReq itemReq, BigDecimal unitPrice,
                                      BigDecimal subtotal, String specDesc) {
        OrderItem orderItem = new OrderItem();
        orderItem.setDishId(dish.getId());
        orderItem.setDishName(dish.getName());
        orderItem.setDishImage(dish.getImage());
        orderItem.setSpec(specDesc.isEmpty() ? null : specDesc);
        orderItem.setPrice(unitPrice);
        orderItem.setQuantity(itemReq.getQuantity());
        orderItem.setSubtotal(subtotal);
        orderItem.setRemark(itemReq.getRemark());
        orderItem.setStatus(0);
        return orderItem;
    }

    private void updateDishStock(Dish dish, int quantity) {
        if (dish.getStock() >= 0) {
            dish.setStock(dish.getStock() - quantity);
        }
        dish.setSales(dish.getSales() + quantity);
        dishMapper.updateById(dish);
    }

    private Order createOrderEntity(String orderNo, Long restaurantId, Long tableId,
                                    String openid, String remark, BigDecimal totalAmount, int itemCount) {
        Order order = new Order();
        order.setOrderNo(orderNo);
        order.setRestaurantId(restaurantId);
        order.setTableId(tableId);
        order.setOpenid(openid);
        order.setTotalAmount(totalAmount);
        order.setStatus(Constants.ORDER_PENDING);
        order.setRemark(remark);
        order.setPaid(Constants.PAYMENT_PENDING);
        order.setItemCount(itemCount);
        return order;
    }

    private void createPayment(Long orderId, BigDecimal amount) {
        Payment payment = new Payment();
        payment.setOrderId(orderId);
        payment.setAmount(amount);
        payment.setPaymentMethod("wechat");
        payment.setStatus(Constants.PAYMENT_PENDING);
        paymentMapper.insert(payment);
    }

    private String generateOrderNo() {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int random = ThreadLocalRandom.current().nextInt(1000, 9999);
        return "RO" + time + random;
    }

    private String getStatusText(int status) {
        return Constants.getOrderStatusText(status);
    }
}
