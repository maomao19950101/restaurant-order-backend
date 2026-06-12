package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 套餐明细实体
 */
@Data
@TableName("combo_item")
public class ComboItem {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 套餐ID
     */
    private Long comboId;

    /**
     * 菜品ID
     */
    private Long dishId;

    /**
     * 菜品名称快照
     */
    private String dishName;

    /**
     * 菜品单价快照
     */
    private BigDecimal dishPrice;

    /**
     * 数量
     */
    private Integer quantity;
}
