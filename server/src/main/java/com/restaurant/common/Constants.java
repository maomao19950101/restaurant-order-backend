package com.restaurant.common;

import java.util.HashMap;
import java.util.Map;

/**
 * 系统常量 - 统一管理状态映射
 */
public class Constants {

    /**
     * 订单状态
     */
    public static final int ORDER_UNPAID = -1;      // 待支付（新增）
    public static final int ORDER_PENDING = 0;      // 待接单
    public static final int ORDER_ACCEPTED = 1;     // 已接单
    public static final int ORDER_COOKING = 2;      // 制作中
    public static final int ORDER_SERVED = 3;       // 已出餐
    public static final int ORDER_COMPLETED = 4;    // 已完成
    public static final int ORDER_CANCELLED = 5;    // 已取消

    public static final Map<Integer, String> ORDER_STATUS_MAP = new HashMap<>() {{
        put(ORDER_UNPAID, "待支付");
        put(ORDER_PENDING, "待接单");
        put(ORDER_ACCEPTED, "已接单");
        put(ORDER_COOKING, "制作中");
        put(ORDER_SERVED, "已出餐");
        put(ORDER_COMPLETED, "已完成");
        put(ORDER_CANCELLED, "已取消");
    }};

    /**
     * 订单项状态
     */
    public static final int ORDER_ITEM_PENDING = 0;    // 待制作
    public static final int ORDER_ITEM_COOKING = 1;    // 制作中
    public static final int ORDER_ITEM_DONE = 2;       // 已出餐

    public static final Map<Integer, String> ORDER_ITEM_STATUS_MAP = Map.of(
            ORDER_ITEM_PENDING, "待制作",
            ORDER_ITEM_COOKING, "制作中",
            ORDER_ITEM_DONE, "已出餐"
    );

    /**
     * 桌台状态
     */
    public static final int TABLE_FREE = 0;         // 空闲
    public static final int TABLE_DINING = 1;       // 用餐中
    public static final int TABLE_CLEANING = 2;     // 待清理

    public static final Map<Integer, String> TABLE_STATUS_MAP = Map.of(
            TABLE_FREE, "空闲",
            TABLE_DINING, "用餐中",
            TABLE_CLEANING, "待清理"
    );

    /**
     * 支付状态
     */
    public static final int PAYMENT_PENDING = 0;    // 待支付
    public static final int PAYMENT_PAID = 1;       // 已支付
    public static final int PAYMENT_REFUNDED = 2;   // 已退款

    public static final Map<Integer, String> PAYMENT_STATUS_MAP = Map.of(
            PAYMENT_PENDING, "待支付",
            PAYMENT_PAID, "已支付",
            PAYMENT_REFUNDED, "已退款"
    );

    /**
     * 餐厅状态
     */
    public static final int RESTAURANT_OPEN = 1;    // 营业
    public static final int RESTAURANT_CLOSED = 0;  // 歇业

    /**
     * 菜品状态
     */
    public static final int DISH_ON = 1;            // 上架
    public static final int DISH_OFF = 0;           // 下架

    /**
     * 管理员角色
     */
    public static final String ROLE_ADMIN = "admin";
    public static final String ROLE_MANAGER = "manager";
    public static final String ROLE_KITCHEN = "kitchen";
    public static final String ROLE_SUPER_ADMIN = "super_admin";

    /**
     * 获取订单状态文本
     */
    public static String getOrderStatusText(int status) {
        return ORDER_STATUS_MAP.getOrDefault(status, "未知");
    }

    /**
     * 获取订单项状态文本
     */
    public static String getOrderItemStatusText(int status) {
        return ORDER_ITEM_STATUS_MAP.getOrDefault(status, "未知");
    }

    /**
     * 获取桌台状态文本
     */
    public static String getTableStatusText(int status) {
        return TABLE_STATUS_MAP.getOrDefault(status, "未知");
    }

    /**
     * 获取支付状态文本
     */
    public static String getPaymentStatusText(int status) {
        return PAYMENT_STATUS_MAP.getOrDefault(status, "未知");
    }
}
