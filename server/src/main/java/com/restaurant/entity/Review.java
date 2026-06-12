package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 评价实体
 */
@Data
@TableName("review")
public class Review {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 订单ID
     */
    private Long orderId;

    /**
     * 订单号
     */
    private String orderNo;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 用户openid
     */
    private String userOpenid;

    /**
     * 评分1-5
     */
    private Integer rating;

    /**
     * 评价内容
     */
    private String content;

    /**
     * 评价标签(JSON数组)
     */
    private String tags;

    /**
     * 是否匿名 0否 1是
     */
    private Integer isAnonymous;

    /**
     * 状态 1正常 0隐藏
     */
    private Integer status;

    /**
     * 商家回复
     */
    private String replyContent;

    /**
     * 回复时间
     */
    private LocalDateTime replyTime;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 评价图片列表（非数据库字段）
     */
    @TableField(exist = false)
    private List<ReviewImage> images;

    /**
     * 用户昵称（非数据库字段，用于显示）
     */
    @TableField(exist = false)
    private String userNickname;

    /**
     * 解析后的标签列表（非数据库字段）
     */
    @TableField(exist = false)
    private List<String> tagList;
}
