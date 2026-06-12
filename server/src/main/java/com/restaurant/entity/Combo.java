package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 套餐实体
 */
@Data
@TableName("combo")
public class Combo {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 套餐名称
     */
    private String name;

    /**
     * 套餐描述
     */
    private String description;

    /**
     * 套餐图片
     */
    private String image;

    /**
     * 原价（单品总价）
     */
    private BigDecimal originalPrice;

    /**
     * 套餐价
     */
    private BigDecimal comboPrice;

    /**
     * 状态 1上架 0下架
     */
    private Integer status;

    /**
     * 排序
     */
    private Integer sortOrder;

    /**
     * 销量
     */
    private Integer sales;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;

    /**
     * 非数据库字段：套餐明细
     */
    @TableField(exist = false)
    private List<ComboItem> items;

    /**
     * 非数据库字段：节省金额
     */
    @TableField(exist = false)
    private BigDecimal saveAmount;
}
