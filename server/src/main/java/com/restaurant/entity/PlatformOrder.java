package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 外卖订单关联实体
 */
@Data
@TableName("platform_order")
public class PlatformOrder {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 平台：meituan=美团, ele=饿了么
     */
    private String platform;

    /**
     * 平台订单号
     */
    private String platformOrderId;

    /**
     * 系统订单ID
     */
    private Long orderId;

    /**
     * 系统订单号
     */
    private String orderNo;

    /**
     * 平台订单状态
     */
    private String status;

    /**
     * 原始订单数据(JSON)
     */
    private String rawData;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
