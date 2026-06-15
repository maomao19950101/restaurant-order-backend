package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("printer")
public class Printer {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long restaurantId;
    private String name;
    private String type;
    private String connectionType;
    private String connectionConfig;
    private String categories;
    private Integer isDefault;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
