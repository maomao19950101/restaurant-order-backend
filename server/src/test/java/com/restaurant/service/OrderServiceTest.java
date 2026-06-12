package com.restaurant.service;

import com.restaurant.common.BusinessException;
import com.restaurant.common.Constants;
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
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * OrderService 单元测试
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderMapper orderMapper;

    @Mock
    private OrderItemMapper orderItemMapper;

    @Mock
    private DishMapper dishMapper;

    @Mock
    private DishSpecMapper dishSpecMapper;

    @Mock
    private DiningTableMapper tableMapper;

    @Mock
    private PaymentMapper paymentMapper;

    @Mock
    private OrderNotificationService notificationService;

    @Mock
    private SharedCartService sharedCartService;

    @InjectMocks
    private OrderService orderService;

    private Dish testDish;
    private DiningTable testTable;

    @BeforeEach
    void setUp() {
        // 准备测试数据
        testDish = new Dish();
        testDish.setId(1L);
        testDish.setRestaurantId(1L);
        testDish.setName("宫保鸡丁");
        testDish.setPrice(BigDecimal.valueOf(38.00));
        testDish.setStatus(Constants.DISH_ON);
        testDish.setStock(100);
        testDish.setSales(0);

        testTable = new DiningTable();
        testTable.setId(1L);
        testTable.setRestaurantId(1L);
        testTable.setTableNo("A1");
        testTable.setStatus(Constants.TABLE_FREE);
    }

    @Test
    void testCreateOrder_Success() {
        // Given
        when(dishMapper.selectById(1L)).thenReturn(testDish);
        when(tableMapper.selectById(1L)).thenReturn(testTable);
        when(orderMapper.insert(any(Order.class))).thenReturn(1);
        when(orderItemMapper.insert(any(OrderItem.class))).thenReturn(1);
        when(paymentMapper.insert(any(Payment.class))).thenReturn(1);
        when(tableMapper.updateById(any(DiningTable.class))).thenReturn(1);
        when(dishMapper.updateById(any(Dish.class))).thenReturn(1);

        OrderService.OrderItemReq itemReq = new OrderService.OrderItemReq();
        itemReq.setDishId(1L);
        itemReq.setQuantity(2);

        // When
        Map<String, Object> result = orderService.createOrder(
                1L, 1L, "test_openid", "不要辣",
                Collections.singletonList(itemReq)
        );

        // Then
        assertNotNull(result);
        assertNotNull(result.get("orderNo"));
        assertEquals(BigDecimal.valueOf(76.00), result.get("totalAmount"));
        assertEquals(Constants.ORDER_PENDING, result.get("status"));

        verify(orderMapper, times(1)).insert(any(Order.class));
        verify(orderItemMapper, times(1)).insert(any(OrderItem.class));
        verify(paymentMapper, times(1)).insert(any(Payment.class));
        verify(notificationService, times(1)).notifyNewOrder(any(Order.class));
    }

    @Test
    void testCreateOrder_EmptyItems_ThrowsException() {
        // Given
        List<OrderService.OrderItemReq> emptyItems = Collections.emptyList();

        // When & Then
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            orderService.createOrder(1L, 1L, "test_openid", null, emptyItems);
        });

        assertEquals("请选择菜品", exception.getMessage());
    }

    @Test
    void testCreateOrder_DishNotFound_ThrowsException() {
        // Given
        when(dishMapper.selectById(999L)).thenReturn(null);

        OrderService.OrderItemReq itemReq = new OrderService.OrderItemReq();
        itemReq.setDishId(999L);
        itemReq.setQuantity(1);

        // When & Then
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            orderService.createOrder(1L, 1L, "test_openid", null,
                    Collections.singletonList(itemReq));
        });

        assertTrue(exception.getMessage().contains("已下架"));
    }

    @Test
    void testCreateOrder_DishOffShelf_ThrowsException() {
        // Given
        testDish.setStatus(Constants.DISH_OFF);
        when(dishMapper.selectById(1L)).thenReturn(testDish);

        OrderService.OrderItemReq itemReq = new OrderService.OrderItemReq();
        itemReq.setDishId(1L);
        itemReq.setQuantity(1);

        // When & Then
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            orderService.createOrder(1L, 1L, "test_openid", null,
                    Collections.singletonList(itemReq));
        });

        assertTrue(exception.getMessage().contains("已下架"));
    }

    @Test
    void testCreateOrder_InsufficientStock_ThrowsException() {
        // Given
        testDish.setStock(1);
        when(dishMapper.selectById(1L)).thenReturn(testDish);

        OrderService.OrderItemReq itemReq = new OrderService.OrderItemReq();
        itemReq.setDishId(1L);
        itemReq.setQuantity(5);

        // When & Then
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            orderService.createOrder(1L, 1L, "test_openid", null,
                    Collections.singletonList(itemReq));
        });

        assertTrue(exception.getMessage().contains("库存不足"));
    }

    @Test
    void testCreateOrder_TableNotFound_ThrowsException() {
        // Given
        when(dishMapper.selectById(1L)).thenReturn(testDish);
        when(tableMapper.selectById(999L)).thenReturn(null);

        OrderService.OrderItemReq itemReq = new OrderService.OrderItemReq();
        itemReq.setDishId(1L);
        itemReq.setQuantity(1);

        // When & Then
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            orderService.createOrder(1L, 999L, "test_openid", null,
                    Collections.singletonList(itemReq));
        });

        assertEquals("桌台不存在", exception.getMessage());
    }

    @Test
    void testCreateOrder_WithSpecs_Success() {
        // Given
        DishSpec spec = new DishSpec();
        spec.setId(1L);
        spec.setDishId(1L);
        spec.setGroupName("份量");
        spec.setValue("大份");
        spec.setPriceDiff(BigDecimal.valueOf(10.00));

        when(dishMapper.selectById(1L)).thenReturn(testDish);
        when(dishSpecMapper.selectById(1L)).thenReturn(spec);
        when(tableMapper.selectById(1L)).thenReturn(testTable);
        when(orderMapper.insert(any(Order.class))).thenReturn(1);
        when(orderItemMapper.insert(any(OrderItem.class))).thenReturn(1);
        when(paymentMapper.insert(any(Payment.class))).thenReturn(1);
        when(tableMapper.updateById(any(DiningTable.class))).thenReturn(1);
        when(dishMapper.updateById(any(Dish.class))).thenReturn(1);

        OrderService.OrderItemReq itemReq = new OrderService.OrderItemReq();
        itemReq.setDishId(1L);
        itemReq.setQuantity(1);
        itemReq.setSpecIds(Collections.singletonList(1L));

        // When
        Map<String, Object> result = orderService.createOrder(
                1L, 1L, "test_openid", null,
                Collections.singletonList(itemReq)
        );

        // Then
        assertEquals(BigDecimal.valueOf(48.00), result.get("totalAmount")); // 38 + 10
    }

    @Test
    void testGetOrderDetail_Success() {
        // Given
        Order order = new Order();
        order.setId(1L);
        order.setOrderNo("RO202401011200001234");
        order.setRestaurantId(1L);
        order.setTableId(1L);
        order.setTotalAmount(BigDecimal.valueOf(76.00));
        order.setStatus(Constants.ORDER_PENDING);

        when(orderMapper.selectOne(any())).thenReturn(order);
        when(orderItemMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(tableMapper.selectById(1L)).thenReturn(testTable);

        // When
        Map<String, Object> result = orderService.getOrderDetail("RO202401011200001234");

        // Then
        assertNotNull(result);
        assertEquals("RO202401011200001234", result.get("orderNo"));
        assertEquals("A1", result.get("tableNo"));
        assertEquals("待接单", result.get("statusText"));
    }

    @Test
    void testGetOrderDetail_NotFound_ThrowsException() {
        // Given
        when(orderMapper.selectOne(any())).thenReturn(null);

        // When & Then
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            orderService.getOrderDetail("NON_EXISTENT");
        });

        assertEquals("订单不存在", exception.getMessage());
    }
}
