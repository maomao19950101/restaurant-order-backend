package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("admin_user")
public class AdminUser {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long restaurantId;
    private String username;
    private String password;
    private String role;
    private Integer status;
    private LocalDateTime createdAt;
}
