package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import com.restaurant.websocket.OrderNotificationService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final DishMapper dishMapper;
    private final DishSpecMapper dishSpecMapper;
    private final DiningTableMapper tableMapper;
    private final PaymentMapper paymentMapper;
    private final DeliveryAddressMapper addressMapper;
    private final DeliveryService deliveryService;
    private final SharedCartService sharedCartService;
    private final OrderNotificationService notificationService;

    @Transactional
    public Map<String, Object> createOrder(Long restaurantId, Long tableId, String openid,
                                            String remark, List<OrderItemReq> items,
                                            Integer orderType, Long addressId) {
        if (items == null || items.isEmpty()) {
            throw new BusinessException("请选择菜品");
        }

        if (orderType == null) orderType = 1;

        DeliveryAddress address = null;
        if (orderType == 3) {
            if (addressId == null) throw new BusinessException("请选择配送地址");
            address = addressMapper.selectById(addressId);
            if (address == null) throw new BusinessException("配送地址不存在");
        }

        DiningTable table = null;
        if (orderType == 1) {
            if (tableId == null) throw new BusinessException("请选择桌台");
            table = tableMapper.selectById(tableId);
            if (table == null || !table.getRestaurantId().equals(restaurantId)) {
                throw new BusinessException("桌台不存在");
            }
        }

        String orderNo = generateOrderNo();
        BigDecimal totalAmount = BigDecimal.ZERO;
        int itemCount = 0;
        List<OrderItem> orderItems = new ArrayList<>();

        for (OrderItemReq itemReq : items) {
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

        BigDecimal deliveryFee = BigDecimal.ZERO;
        if (orderType == 3 && address != null) {
            deliveryFee = deliveryService.calculateDeliveryFee(restaurantId, address, totalAmount);
            if (deliveryFee.compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException("超出配送范围");
            }
        }
        totalAmount = totalAmount.add(deliveryFee);

        String pickupCode = null;
        if (orderType == 2) {
            pickupCode = String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
        }

        Order order = new Order();
        order.setOrderNo(orderNo);
        order.setRestaurantId(restaurantId);
        order.setTableId(orderType == 1 ? tableId : null);
        order.setOrderType(orderType);
        order.setAddressId(orderType == 3 ? addressId : null);
        order.setDeliveryFee(deliveryFee);
        order.setPickupCode(pickupCode);
        order.setOpenid(openid);
        order.setTotalAmount(totalAmount);
        order.setStatus(-1);
        order.setRemark(remark);
        order.setPaid(0);
        order.setItemCount(itemCount);
        orderMapper.insert(order);

        for (OrderItem item : orderItems) {
            item.setOrderId(order.getId());
            orderItemMapper.insert(item);
        }

        if (table != null) {
            table.setStatus(1);
            tableMapper.updateById(table);
        }

        Payment payment = new Payment();
        payment.setOrderId(order.getId());
        payment.setAmount(totalAmount);
        payment.setPaymentMethod("wechat");
        payment.setStatus(0);
        paymentMapper.insert(payment);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("totalAmount", totalAmount);
        result.put("deliveryFee", deliveryFee);
        result.put("status", order.getStatus());
        result.put("orderType", orderType);
        result.put("pickupCode", pickupCode);
        result.put("needPayment", true);
        return result;
    }

    public Map<String, Object> createOrderFromSharedCart(Long restaurantId, Long tableId,
                                                          String memberId, String remark) {
        Map<String, Object> cart = sharedCartService.getAllItems(restaurantId, tableId);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cartItems = (List<Map<String, Object>>) cart.get("items");

        if (cartItems == null || cartItems.isEmpty()) {
            throw new BusinessException("购物车为空");
        }

        List<OrderItemReq> items = new ArrayList<>();
        for (Map<String, Object> ci : cartItems) {
            OrderItemReq req = new OrderItemReq();
            req.setDishId(Long.valueOf(ci.get("dishId").toString()));
            req.setQuantity(((Number) ci.get("quantity")).intValue());
            items.add(req);
        }

        Map<String, Object> result = createOrder(restaurantId, tableId, memberId, remark, items, 1, null);

        sharedCartService.clearCart(restaurantId, tableId);

        notificationService.notifyTableCart(restaurantId, tableId,
                Map.of("type", "ORDER_SUBMITTED", "memberId", memberId));

        return result;
    }

    @Transactional
    public void addItemsToOrder(Order order, List<Map<String, Object>> itemsList) {
        BigDecimal addedAmount = BigDecimal.ZERO;
        int addedCount = 0;

        for (Map<String, Object> itemReq : itemsList) {
            Long dishId = Long.valueOf(itemReq.get("dishId").toString());
            int quantity = ((Number) itemReq.get("quantity")).intValue();

            Dish dish = dishMapper.selectById(dishId);
            if (dish == null || dish.getStatus() != 1) {
                throw new BusinessException("菜品已下架");
            }
            if (dish.getStock() >= 0 && dish.getStock() < quantity) {
                throw new BusinessException("菜品库存不足");
            }

            BigDecimal unitPrice = dish.getPrice();
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
            addedAmount = addedAmount.add(subtotal);
            addedCount += quantity;

            OrderItem orderItem = new OrderItem();
            orderItem.setOrderId(order.getId());
            orderItem.setDishId(dish.getId());
            orderItem.setDishName(dish.getName());
            orderItem.setDishImage(dish.getImage());
            orderItem.setPrice(unitPrice);
            orderItem.setQuantity(quantity);
            orderItem.setSubtotal(subtotal);
            orderItem.setRemark((String) itemReq.getOrDefault("remark", ""));
            orderItem.setStatus(0);
            orderItemMapper.insert(orderItem);

            if (dish.getStock() >= 0) {
                dish.setStock(dish.getStock() - quantity);
            }
            dish.setSales(dish.getSales() + quantity);
            dishMapper.updateById(dish);
        }

        order.setTotalAmount(order.getTotalAmount().add(addedAmount));
        order.setItemCount(order.getItemCount() + addedCount);
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);

        Payment payment = paymentMapper.selectOne(
                new LambdaQueryWrapper<Payment>().eq(Payment::getOrderId, order.getId()));
        if (payment != null) {
            payment.setAmount(order.getTotalAmount());
            paymentMapper.updateById(payment);
        }

        notificationService.notifyKitchen(order.getRestaurantId(), Map.of(
                "type", "NEW_ORDER", "order", order));
        notificationService.notifyCustomer(order.getOrderNo(), Map.of(
                "type", "STATUS_CHANGE", "status", order.getStatus()));
    }

    private String generateOrderNo() {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int random = ThreadLocalRandom.current().nextInt(1000, 9999);
        return "RO" + time + random;
    }

    @Data
    public static class OrderItemReq {
        private Long dishId;
        private Integer quantity;
        private List<Long> specIds;
        private String remark;
    }
}
