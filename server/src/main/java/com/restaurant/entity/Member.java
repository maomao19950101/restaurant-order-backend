package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会员实体
 */
@Data
@TableName("member")
public class Member {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 微信openid
     */
    private String openid;

    /**
     * 昵称
     */
    private String nickname;

    /**
     * 头像
     */
    private String avatar;

    /**
     * 手机号
     */
    private String phone;

    /**
     * 会员等级ID
     */
    private Long levelId;

    /**
     * 当前积分
     */
    private Integer points;

    /**
     * 累计积分
     */
    private Integer totalPoints;

    /**
     * 累计消费
     */
    private BigDecimal totalSpent;

    /**
     * 订单数量
     */
    private Integer orderCount;

    /**
     * 状态 1正常 0禁用
     */
    private Integer status;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;

    /**
     * 会员等级名称（非数据库字段）
     */
    @TableField(exist = false)
    private String levelName;

    /**
     * 会员折扣率（非数据库字段）
     */
    @TableField(exist = false)
    private BigDecimal levelDiscount;
}
