package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("restaurant")
public class Restaurant {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属集团ID
     */
    private Long groupId;

    private String name;

    /**
     * 门店编码
     */
    private String code;

    private String address;
    private String phone;
    private String logo;
    private String businessHours;

    /**
     * 纬度
     */
    private BigDecimal latitude;

    /**
     * 经度
     */
    private BigDecimal longitude;

    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
