package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小票模板实体
 */
@Data
@TableName("receipt_template")
public class ReceiptTemplate {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long restaurantId;
    private String name;
    private String content;
    private Integer isDefault;
    private Integer status;
    private LocalDateTime createdAt;
}
