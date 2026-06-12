package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("`order`")
public class Order {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long restaurantId;
    private Long tableId;
    private String openid;
    private BigDecimal totalAmount;
    private Integer status;
    private String remark;
    private Integer paid;
    private Integer itemCount;

    /**
     * 催单次数
     */
    private Integer urgeCount;

    /**
     * 最后催单时间
     */
    private LocalDateTime lastUrgeTime;

    /**
     * 是否已叫号 0未叫 1已叫
     */
    private Integer called;

    /**
     * 叫号时间
     */
    private LocalDateTime calledAt;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
