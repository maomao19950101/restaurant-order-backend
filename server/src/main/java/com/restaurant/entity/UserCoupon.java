package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户优惠券实体
 */
@Data
@TableName("user_coupon")
public class UserCoupon {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 会员ID
     */
    private Long memberId;

    /**
     * 优惠券模板ID
     */
    private Long templateId;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 使用的订单号
     */
    private String orderNo;

    /**
     * 状态 0未使用 1已使用 2已过期
     */
    private Integer status;

    /**
     * 领取时间
     */
    private LocalDateTime receivedAt;

    /**
     * 使用时间
     */
    private LocalDateTime usedAt;

    /**
     * 过期时间
     */
    private LocalDateTime expireAt;

    /**
     * 优惠券名称（非数据库字段）
     */
    @TableField(exist = false)
    private String couponName;

    /**
     * 优惠券类型（非数据库字段）
     */
    @TableField(exist = false)
    private String couponType;

    /**
     * 优惠值（非数据库字段）
     */
    @TableField(exist = false)
    private BigDecimal couponValue;

    /**
     * 最低消费金额（非数据库字段）
     */
    @TableField(exist = false)
    private BigDecimal minAmount;
}
