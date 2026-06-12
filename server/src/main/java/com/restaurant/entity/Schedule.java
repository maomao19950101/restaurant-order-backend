package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 员工排班实体
 */
@Data
@TableName("schedule")
public class Schedule {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 员工ID
     */
    private Long adminUserId;

    /**
     * 排班日期
     */
    private LocalDate scheduleDate;

    /**
     * 班次：morning=早班, afternoon=中班, evening=晚班, full=全天
     */
    private String shift;

    /**
     * 上班时间
     */
    private LocalTime startTime;

    /**
     * 下班时间
     */
    private LocalTime endTime;

    /**
     * 状态 1正常 0取消
     */
    private Integer status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}
