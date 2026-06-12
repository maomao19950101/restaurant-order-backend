package com.restaurant.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Constants 单元测试
 */
class ConstantsTest {

    @Test
    void testOrderStatusConstants() {
        assertEquals(0, Constants.ORDER_PENDING);
        assertEquals(1, Constants.ORDER_ACCEPTED);
        assertEquals(2, Constants.ORDER_COOKING);
        assertEquals(3, Constants.ORDER_SERVED);
        assertEquals(4, Constants.ORDER_COMPLETED);
        assertEquals(5, Constants.ORDER_CANCELLED);
    }

    @Test
    void testOrderStatusMap() {
        assertEquals("待接单", Constants.ORDER_STATUS_MAP.get(0));
        assertEquals("已接单", Constants.ORDER_STATUS_MAP.get(1));
        assertEquals("制作中", Constants.ORDER_STATUS_MAP.get(2));
        assertEquals("已出餐", Constants.ORDER_STATUS_MAP.get(3));
        assertEquals("已完成", Constants.ORDER_STATUS_MAP.get(4));
        assertEquals("已取消", Constants.ORDER_STATUS_MAP.get(5));
    }

    @Test
    void testGetOrderStatusText() {
        assertEquals("待接单", Constants.getOrderStatusText(0));
        assertEquals("已接单", Constants.getOrderStatusText(1));
        assertEquals("制作中", Constants.getOrderStatusText(2));
        assertEquals("已出餐", Constants.getOrderStatusText(3));
        assertEquals("已完成", Constants.getOrderStatusText(4));
        assertEquals("已取消", Constants.getOrderStatusText(5));
        assertEquals("未知", Constants.getOrderStatusText(99));
    }

    @Test
    void testTableStatusConstants() {
        assertEquals(0, Constants.TABLE_FREE);
        assertEquals(1, Constants.TABLE_DINING);
        assertEquals(2, Constants.TABLE_CLEANING);
    }

    @Test
    void testGetTableStatusText() {
        assertEquals("空闲", Constants.getTableStatusText(0));
        assertEquals("用餐中", Constants.getTableStatusText(1));
        assertEquals("待清理", Constants.getTableStatusText(2));
        assertEquals("未知", Constants.getTableStatusText(99));
    }

    @Test
    void testPaymentStatusConstants() {
        assertEquals(0, Constants.PAYMENT_PENDING);
        assertEquals(1, Constants.PAYMENT_PAID);
        assertEquals(2, Constants.PAYMENT_REFUNDED);
    }

    @Test
    void testGetPaymentStatusText() {
        assertEquals("待支付", Constants.getPaymentStatusText(0));
        assertEquals("已支付", Constants.getPaymentStatusText(1));
        assertEquals("已退款", Constants.getPaymentStatusText(2));
        assertEquals("未知", Constants.getPaymentStatusText(99));
    }

    @Test
    void testDishStatusConstants() {
        assertEquals(1, Constants.DISH_ON);
        assertEquals(0, Constants.DISH_OFF);
    }

    @Test
    void testRoleConstants() {
        assertEquals("admin", Constants.ROLE_ADMIN);
        assertEquals("manager", Constants.ROLE_MANAGER);
        assertEquals("kitchen", Constants.ROLE_KITCHEN);
        assertEquals("super_admin", Constants.ROLE_SUPER_ADMIN);
    }
}
