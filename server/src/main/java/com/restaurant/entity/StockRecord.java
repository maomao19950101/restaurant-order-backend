package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存变动记录实体
 */
@Data
@TableName("stock_record")
public class StockRecord {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 食材ID
     */
    private Long ingredientId;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 类型：in=入库, out=出库, adjust=盘点调整, waste=损耗
     */
    private String type;

    /**
     * 变动数量（正数入库，负数出库）
     */
    private BigDecimal quantity;

    /**
     * 变动前库存
     */
    private BigDecimal beforeStock;

    /**
     * 变动后库存
     */
    private BigDecimal afterStock;

    /**
     * 备注
     */
    private String remark;

    /**
     * 操作人
     */
    private String operator;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}
