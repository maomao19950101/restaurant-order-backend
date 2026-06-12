package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 桌台合并记录实体
 */
@Data
@TableName("table_merge")
public class TableMerge {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long restaurantId;
    private Long primaryTableId;
    private Long mergedTableId;
    private Integer status; // 1已合并 0已拆分
    private LocalDateTime createdAt;
}
