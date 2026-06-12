package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 餐厅集团/品牌实体
 */
@Data
@TableName("restaurant_group")
public class RestaurantGroup {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    private String logo;
    private String contactName;
    private String contactPhone;
    private Integer status;
    private LocalDateTime createdAt;
}
