package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("points_record")
public class PointsRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String openid;
    private Long restaurantId;
    private Integer points;
    private String type;
    private String description;
    private Long orderId;
    private LocalDateTime createdAt;
}
