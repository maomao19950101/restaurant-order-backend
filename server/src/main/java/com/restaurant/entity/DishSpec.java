package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
@TableName("dish_spec")
public class DishSpec {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long dishId;
    private String groupName;
    private String value;
    private BigDecimal priceDiff;
    private Integer sortOrder;
}
