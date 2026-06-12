package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("dish")
public class Dish {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long restaurantId;
    private Long categoryId;
    private String name;
    private String description;

    /**
     * 基础价格
     */
    private BigDecimal price;

    private String image;
    private Integer status;
    private Integer stock;
    private Integer sales;
    private Integer sortOrder;

    /**
     * 高峰价（为空则使用基础价格）
     */
    private BigDecimal peakPrice;

    /**
     * 闲时价（为空则使用基础价格）
     */
    private BigDecimal offPeakPrice;

    /**
     * 高峰时段JSON
     * 格式: [{"start":"11:00","end":"13:00"},{"start":"17:00","end":"20:00"}]
     */
    private String peakHours;

    /**
     * 成本价（用于毛利分析）
     */
    private BigDecimal costPrice;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * 非数据库字段：当前生效价格
     */
    @TableField(exist = false)
    private BigDecimal currentPrice;

    /**
     * 非数据库字段：是否为高峰时段
     */
    @TableField(exist = false)
    private Boolean isPeakHour;

    /**
     * 非数据库字段：价格标签（原价、高峰价、闲时价）
     */
    @TableField(exist = false)
    private String priceLabel;
}
