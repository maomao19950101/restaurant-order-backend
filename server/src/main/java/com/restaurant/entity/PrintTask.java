package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 打印任务实体
 */
@Data
@TableName("print_task")
public class PrintTask {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long restaurantId;
    private Long printerId;
    private Long orderId;
    private String type; // receipt, kitchen, label
    private String content;
    private Integer status; // 0待打印 1打印中 2已完成 3失败
    private String errorMsg;
    private LocalDateTime createdAt;
    private LocalDateTime printedAt;
}
