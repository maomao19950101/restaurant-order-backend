package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("review")
public class Review {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long restaurantId;
    private Long orderId;
    private String orderNo;
    private String openid;
    private String nickname;
    private String avatar;
    private Integer rating;
    private String tags;
    private String content;
    private String images;
    private Integer isAnonymous;
    private String reply;
    private LocalDateTime replyTime;
    private Integer status;
    private LocalDateTime createdAt;
}
