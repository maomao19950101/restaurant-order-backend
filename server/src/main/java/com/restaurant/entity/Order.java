package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import java.util.List;

@Data
@TableName("`order`")
public class Order {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long restaurantId;
    private Long tableId;
    private Integer orderType;
    private Long addressId;
    private BigDecimal deliveryFee;
    private String pickupCode;
    private String openid;
    private BigDecimal totalAmount;
    private Integer status;
    private String remark;
    private Integer paid;
    private Integer itemCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private List<OrderItem> items;

    @TableField(exist = false)
    private Integer urgeCount;

    @TableField(exist = false)
    private LocalDateTime lastUrgeTime;

    @TableField(exist = false)
    private String addressDetail;

    public LocalDateTime getCreateTime() {
        return createdAt;
    }
}
