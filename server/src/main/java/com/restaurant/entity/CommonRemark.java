package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 常用备注实体
 */
@Data
@TableName("common_remark")
public class CommonRemark {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 备注内容
     */
    private String content;

    /**
     * 排序
     */
    private Integer sortOrder;

    /**
     * 状态 1启用 0禁用
     */
    private Integer status;
}
