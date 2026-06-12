package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 积分记录实体
 */
@Data
@TableName("points_record")
public class PointsRecord {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 会员ID
     */
    private Long memberId;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 关联订单号
     */
    private String orderNo;

    /**
     * 积分变动（正数增加，负数减少）
     */
    private Integer points;

    /**
     * 类型：order=订单, exchange=兑换, refund=退款, gift=赠送
     */
    private String type;

    /**
     * 描述
     */
    private String description;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}
