package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 考勤记录实体
 */
@Data
@TableName("attendance")
public class Attendance {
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
     * 排班ID
     */
    private Long scheduleId;

    /**
     * 考勤日期
     */
    private LocalDate attendanceDate;

    /**
     * 上班打卡时间
     */
    private LocalDateTime clockIn;

    /**
     * 下班打卡时间
     */
    private LocalDateTime clockOut;

    /**
     * 状态 0正常 1迟到 2早退 3缺勤 4请假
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
