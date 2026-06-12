package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 消息发送记录实体
 */
@Data
@TableName("message_log")
public class MessageLog {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 模板编码
     */
    private String templateCode;

    /**
     * 类型：wechat=微信, sms=短信, site=站内信
     */
    private String type;

    /**
     * 接收者（openid/手机号/用户ID）
     */
    private String receiver;

    /**
     * 发送内容
     */
    private String content;

    /**
     * 状态 0待发送 1已发送 2发送失败
     */
    private Integer status;

    /**
     * 错误信息
     */
    private String errorMsg;

    /**
     * 发送时间
     */
    private LocalDateTime sentAt;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}
