package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.Attendance;
import com.restaurant.entity.Schedule;
import com.restaurant.mapper.AttendanceMapper;
import com.restaurant.mapper.ScheduleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * 排班服务 - 员工排班和考勤管理
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduleService {

    private final ScheduleMapper scheduleMapper;
    private final AttendanceMapper attendanceMapper;

    /**
     * 获取排班列表
     */
    public List<Schedule> getSchedules(Long restaurantId, LocalDate startDate, LocalDate endDate) {
        return scheduleMapper.selectList(
                new LambdaQueryWrapper<Schedule>()
                        .eq(Schedule::getRestaurantId, restaurantId)
                        .ge(Schedule::getScheduleDate, startDate)
                        .le(Schedule::getScheduleDate, endDate)
                        .eq(Schedule::getStatus, 1)
                        .orderByAsc(Schedule::getScheduleDate, Schedule::getShift));
    }

    /**
     * 获取员工排班
     */
    public List<Schedule> getUserSchedules(Long adminUserId, LocalDate startDate, LocalDate endDate) {
        return scheduleMapper.selectList(
                new LambdaQueryWrapper<Schedule>()
                        .eq(Schedule::getAdminUserId, adminUserId)
                        .ge(Schedule::getScheduleDate, startDate)
                        .le(Schedule::getScheduleDate, endDate)
                        .eq(Schedule::getStatus, 1)
                        .orderByAsc(Schedule::getScheduleDate));
    }

    /**
     * 创建排班
     */
    @Transactional
    public Schedule createSchedule(Schedule schedule) {
        // 检查是否已有排班
        Long existCount = scheduleMapper.selectCount(
                new LambdaQueryWrapper<Schedule>()
                        .eq(Schedule::getAdminUserId, schedule.getAdminUserId())
                        .eq(Schedule::getScheduleDate, schedule.getScheduleDate())
                        .eq(Schedule::getShift, schedule.getShift())
                        .eq(Schedule::getStatus, 1));

        if (existCount > 0) {
            throw new BusinessException("该员工在此时段已有排班");
        }

        schedule.setStatus(1);
        schedule.setCreatedAt(LocalDateTime.now());
        scheduleMapper.insert(schedule);

        log.info("创建排班: 员工{}, 日期{}, 班次{}", schedule.getAdminUserId(),
                schedule.getScheduleDate(), schedule.getShift());

        return schedule;
    }

    /**
     * 更新排班
     */
    @Transactional
    public void updateSchedule(Schedule schedule) {
        scheduleMapper.updateById(schedule);
    }

    /**
     * 取消排班
     */
    @Transactional
    public void cancelSchedule(Long id) {
        Schedule schedule = scheduleMapper.selectById(id);
        if (schedule == null) {
            throw new BusinessException("排班不存在");
        }

        schedule.setStatus(0);
        scheduleMapper.updateById(schedule);

        log.info("取消排班: {}", id);
    }

    /**
     * 批量创建排班
     */
    @Transactional
    public List<Schedule> batchCreateSchedule(List<Schedule> schedules) {
        List<Schedule> result = new ArrayList<>();
        for (Schedule schedule : schedules) {
            try {
                Schedule created = createSchedule(schedule);
                result.add(created);
            } catch (BusinessException e) {
                log.warn("跳过重复排班: {}", e.getMessage());
            }
        }
        return result;
    }

    /**
     * 上班打卡
     */
    @Transactional
    public Attendance clockIn(Long adminUserId, Long restaurantId, Long scheduleId) {
        LocalDate today = LocalDate.now();

        // 检查是否已打卡
        Attendance existAttendance = attendanceMapper.selectOne(
                new LambdaQueryWrapper<Attendance>()
                        .eq(Attendance::getAdminUserId, adminUserId)
                        .eq(Attendance::getAttendanceDate, today));

        if (existAttendance != null && existAttendance.getClockIn() != null) {
            throw new BusinessException("今日已打卡");
        }

        // 获取排班信息
        Schedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null) {
            throw new BusinessException("排班不存在");
        }

        // 判断是否迟到
        LocalDateTime now = LocalDateTime.now();
        int status = 0; // 正常
        if (schedule.getStartTime() != null) {
            LocalDateTime scheduledStart = today.atTime(schedule.getStartTime());
            if (now.isAfter(scheduledStart)) {
                status = 1; // 迟到
            }
        }

        // 创建或更新考勤记录
        Attendance attendance;
        if (existAttendance != null) {
            attendance = existAttendance;
        } else {
            attendance = new Attendance();
            attendance.setRestaurantId(restaurantId);
            attendance.setAdminUserId(adminUserId);
            attendance.setScheduleId(scheduleId);
            attendance.setAttendanceDate(today);
        }

        attendance.setClockIn(now);
        attendance.setStatus(status);
        attendance.setCreatedAt(LocalDateTime.now());

        if (existAttendance != null) {
            attendanceMapper.updateById(attendance);
        } else {
            attendanceMapper.insert(attendance);
        }

        log.info("员工 {} 打卡上班, 状态: {}", adminUserId, status == 0 ? "正常" : "迟到");

        return attendance;
    }

    /**
     * 下班打卡
     */
    @Transactional
    public Attendance clockOut(Long adminUserId) {
        LocalDate today = LocalDate.now();

        Attendance attendance = attendanceMapper.selectOne(
                new LambdaQueryWrapper<Attendance>()
                        .eq(Attendance::getAdminUserId, adminUserId)
                        .eq(Attendance::getAttendanceDate, today));

        if (attendance == null) {
            throw new BusinessException("今日未上班打卡");
        }

        if (attendance.getClockOut() != null) {
            throw new BusinessException("今日已下班打卡");
        }

        // 获取排班信息
        Schedule schedule = scheduleMapper.selectById(attendance.getScheduleId());

        // 判断是否早退
        LocalDateTime now = LocalDateTime.now();
        if (schedule != null && schedule.getEndTime() != null) {
            LocalDateTime scheduledEnd = today.atTime(schedule.getEndTime());
            if (now.isBefore(scheduledEnd)) {
                attendance.setStatus(2); // 早退
            }
        }

        attendance.setClockOut(now);
        attendanceMapper.updateById(attendance);

        log.info("员工 {} 打卡下班", adminUserId);

        return attendance;
    }

    /**
     * 获取考勤记录
     */
    public List<Attendance> getAttendances(Long restaurantId, LocalDate startDate, LocalDate endDate) {
        return attendanceMapper.selectList(
                new LambdaQueryWrapper<Attendance>()
                        .eq(Attendance::getRestaurantId, restaurantId)
                        .ge(Attendance::getAttendanceDate, startDate)
                        .le(Attendance::getAttendanceDate, endDate)
                        .orderByDesc(Attendance::getAttendanceDate));
    }

    /**
     * 获取员工考勤记录
     */
    public List<Attendance> getUserAttendances(Long adminUserId, LocalDate startDate, LocalDate endDate) {
        return attendanceMapper.selectList(
                new LambdaQueryWrapper<Attendance>()
                        .eq(Attendance::getAdminUserId, adminUserId)
                        .ge(Attendance::getAttendanceDate, startDate)
                        .le(Attendance::getAttendanceDate, endDate)
                        .orderByDesc(Attendance::getAttendanceDate));
    }

    /**
     * 获取考勤统计
     */
    public Map<String, Object> getAttendanceStats(Long restaurantId, LocalDate startDate, LocalDate endDate) {
        List<Attendance> attendances = getAttendances(restaurantId, startDate, endDate);

        int totalDays = attendances.size();
        int normalDays = (int) attendances.stream().filter(a -> a.getStatus() == 0).count();
        int lateDays = (int) attendances.stream().filter(a -> a.getStatus() == 1).count();
        int earlyDays = (int) attendances.stream().filter(a -> a.getStatus() == 2).count();
        int absentDays = (int) attendances.stream().filter(a -> a.getStatus() == 3).count();
        int leaveDays = (int) attendances.stream().filter(a -> a.getStatus() == 4).count();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalDays", totalDays);
        stats.put("normalDays", normalDays);
        stats.put("lateDays", lateDays);
        stats.put("earlyDays", earlyDays);
        stats.put("absentDays", absentDays);
        stats.put("leaveDays", leaveDays);

        return stats;
    }
}
