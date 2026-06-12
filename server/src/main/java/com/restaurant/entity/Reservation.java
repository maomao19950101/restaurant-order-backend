package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 桌台预约实体
 */
@Data
@TableName("reservation")
public class Reservation {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 桌台ID（可选，不指定则自动分配）
     */
    private Long tableId;

    /**
     * 顾客姓名
     */
    private String customerName;

    /**
     * 顾客手机号
     */
    private String customerPhone;

    /**
     * 用餐人数
     */
    private Integer partySize;

    /**
     * 预约时间
     */
    private LocalDateTime reservationTime;

    /**
     * 状态：0待确认 1已确认 2已取消 3已完成 4已过期
     */
    private Integer status;

    /**
     * 顾客openid
     */
    private String openid;

    /**
     * 备注
     */
    private String remark;

    /**
     * 确认时间
     */
    private LocalDateTime confirmedAt;

    /**
     * 取消时间
     */
    private LocalDateTime cancelledAt;

    /**
     * 取消原因
     */
    private String cancelReason;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
