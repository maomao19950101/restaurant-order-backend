package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内消息实体
 */
@Data
@TableName("site_message")
public class SiteMessage {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 用户类型：customer=顾客, admin=管理员
     */
    private String userType;

    /**
     * 用户ID（openid/管理员ID）
     */
    private String userId;

    /**
     * 消息标题
     */
    private String title;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 类型：order=订单, system=系统, promotion=营销
     */
    private String type;

    /**
     * 关联ID（订单号等）
     */
    private String refId;

    /**
     * 是否已读 0未读 1已读
     */
    private Integer isRead;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}
