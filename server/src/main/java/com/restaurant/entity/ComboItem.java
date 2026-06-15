package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

@Data
@TableName("combo_item")
public class ComboItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long comboId;
    private Long dishId;
    private Integer quantity;
}
