package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("combo")
public class Combo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long restaurantId;
    private String name;
    private String description;
    private String image;
    private BigDecimal originalPrice;
    private BigDecimal comboPrice;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
