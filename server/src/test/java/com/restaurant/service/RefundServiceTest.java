package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import com.restaurant.websocket.OrderNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefundServiceTest {

    @Mock private OrderMapper orderMapper;
    @Mock private OrderItemMapper orderItemMapper;
    @Mock private DishMapper dishMapper;
    @Mock private PaymentMapper paymentMapper;
    @Mock private DiningTableMapper tableMapper;
    @Mock private OrderNotificationService notificationService;

    @InjectMocks
    private RefundService refundService;

    private Order paidOrder;
    private OrderItem orderItem;
    private Dish dish;
    private Payment payment;

    @BeforeEach
    void setUp() {
        paidOrder = new Order();
        paidOrder.setId(1L);
        paidOrder.setOrderNo("RO202606151200001234");
        paidOrder.setRestaurantId(1L);
        paidOrder.setTableId(1L);
        paidOrder.setStatus(1);
        paidOrder.setPaid(1);
        paidOrder.setTotalAmount(new BigDecimal("50.00"));

        orderItem = new OrderItem();
        orderItem.setId(1L);
        orderItem.setOrderId(1L);
        orderItem.setDishId(1L);
        orderItem.setQuantity(2);
        orderItem.setSubtotal(new BigDecimal("40.00"));

        dish = new Dish();
        dish.setId(1L);
        dish.setStock(10);
        dish.setSales(20);

        payment = new Payment();
        payment.setId(1L);
        payment.setOrderId(1L);
        payment.setStatus(1);
    }

    @Test
    void refundFullOrder_success() {
        when(orderMapper.selectById(1L)).thenReturn(paidOrder);
        when(orderItemMapper.selectList(any())).thenReturn(List.of(orderItem));
        when(dishMapper.selectById(1L)).thenReturn(dish);
        when(paymentMapper.selectOne(any())).thenReturn(payment);
        when(tableMapper.selectById(1L)).thenReturn(new DiningTable());

        Map<String, Object> result = refundService.refundOrder(1L, "顾客要求", true);

        assertEquals("RO202606151200001234", result.get("orderNo"));
        assertEquals(0, new BigDecimal("50.00").compareTo((BigDecimal) result.get("refundAmount")));
        verify(orderMapper).updateById(argThat(o -> o.getStatus() == 5));
        verify(dishMapper).updateById(argThat(d -> d.getStock() == 12));
    }

    @Test
    void refundOrder_throwsWhenNotPaid() {
        Order unpaidOrder = new Order();
        unpaidOrder.setId(2L);
        unpaidOrder.setStatus(0);
        unpaidOrder.setPaid(0);
        when(orderMapper.selectById(2L)).thenReturn(unpaidOrder);

        assertThrows(BusinessException.class, () -> refundService.refundOrder(2L, "test", true));
    }

    @Test
    void refundOrder_throwsWhenAlreadyCancelled() {
        Order cancelledOrder = new Order();
        cancelledOrder.setId(3L);
        cancelledOrder.setStatus(5);
        cancelledOrder.setPaid(1);
        when(orderMapper.selectById(3L)).thenReturn(cancelledOrder);

        assertThrows(BusinessException.class, () -> refundService.refundOrder(3L, "test", true));
    }

    @Test
    void refundOrder_throwsWhenOrderNotFound() {
        when(orderMapper.selectById(999L)).thenReturn(null);
        assertThrows(BusinessException.class, () -> refundService.refundOrder(999L, "test", true));
    }
}
