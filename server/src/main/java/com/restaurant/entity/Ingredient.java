package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 食材库存实体
 */
@Data
@TableName("ingredient")
public class Ingredient {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 食材名称
     */
    private String name;

    /**
     * 分类
     */
    private String category;

    /**
     * 单位（kg/g/个/ml等）
     */
    private String unit;

    /**
     * 当前库存
     */
    private BigDecimal stock;

    /**
     * 最低库存预警
     */
    private BigDecimal minStock;

    /**
     * 成本价
     */
    private BigDecimal costPrice;

    /**
     * 状态 1启用 0禁用
     */
    private Integer status;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
