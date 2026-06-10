package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("dining_table")
public class DiningTable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long restaurantId;
    private String tableNo;
    private Integer seats;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
