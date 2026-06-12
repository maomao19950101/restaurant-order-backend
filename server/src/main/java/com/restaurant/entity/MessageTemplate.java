package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 消息模板实体
 */
@Data
@TableName("message_template")
public class MessageTemplate {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 餐厅ID（NULL为系统级）
     */
    private Long restaurantId;

    /**
     * 模板编码
     */
    private String code;

    /**
     * 模板名称
     */
    private String name;

    /**
     * 类型：wechat=微信, sms=短信, site=站内信
     */
    private String type;

    /**
     * 模板内容
     */
    private String content;

    /**
     * 变量说明(JSON)
     */
    private String variables;

    /**
     * 状态 1启用 0禁用
     */
    private Integer status;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}
