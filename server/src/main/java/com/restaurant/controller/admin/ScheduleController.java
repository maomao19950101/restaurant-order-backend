package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.entity.Attendance;
import com.restaurant.entity.Schedule;
import com.restaurant.service.ScheduleService;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * 排班控制器 - 员工排班和考勤管理
 */
@RestController
@RequestMapping("/api/admin/schedule")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    /**
     * 获取排班列表
     */
    @GetMapping("/list")
    public Result<?> getSchedules(@RequestParam Long restaurantId,
                                   @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
                                   @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        List<Schedule> result = scheduleService.getSchedules(restaurantId, startDate, endDate);
        return Result.ok(result);
    }

    /**
     * 获取员工排班
     */
    @GetMapping("/user/{adminUserId}")
    public Result<?> getUserSchedules(@PathVariable Long adminUserId,
                                       @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
                                       @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        List<Schedule> result = scheduleService.getUserSchedules(adminUserId, startDate, endDate);
        return Result.ok(result);
    }

    /**
     * 创建排班
     */
    @Data
    public static class CreateScheduleRequest {
        @NotNull(message = "员工ID不能为空")
        private Long adminUserId;

        @NotNull(message = "排班日期不能为空")
        @DateTimeFormat(pattern = "yyyy-MM-dd")
        private LocalDate scheduleDate;

        @NotNull(message = "班次不能为空")
        private String shift;

        @DateTimeFormat(pattern = "HH:mm")
        private LocalTime startTime;

        @DateTimeFormat(pattern = "HH:mm")
        private LocalTime endTime;

        private String remark;
    }

    @PostMapping("/create")
    public Result<?> createSchedule(@RequestParam Long restaurantId,
                                     @RequestBody CreateScheduleRequest req) {
        Schedule schedule = new Schedule();
        schedule.setRestaurantId(restaurantId);
        schedule.setAdminUserId(req.getAdminUserId());
        schedule.setScheduleDate(req.getScheduleDate());
        schedule.setShift(req.getShift());
        schedule.setStartTime(req.getStartTime());
        schedule.setEndTime(req.getEndTime());
        schedule.setRemark(req.getRemark());

        Schedule result = scheduleService.createSchedule(schedule);
        return Result.ok(result);
    }

    /**
     * 更新排班
     */
    @PutMapping("/{id}")
    public Result<?> updateSchedule(@PathVariable Long id,
                                     @RequestBody CreateScheduleRequest req) {
        Schedule schedule = new Schedule();
        schedule.setId(id);
        schedule.setAdminUserId(req.getAdminUserId());
        schedule.setScheduleDate(req.getScheduleDate());
        schedule.setShift(req.getShift());
        schedule.setStartTime(req.getStartTime());
        schedule.setEndTime(req.getEndTime());
        schedule.setRemark(req.getRemark());

        scheduleService.updateSchedule(schedule);
        return Result.ok("更新成功");
    }

    /**
     * 取消排班
     */
    @DeleteMapping("/{id}")
    public Result<?> cancelSchedule(@PathVariable Long id) {
        scheduleService.cancelSchedule(id);
        return Result.ok("取消成功");
    }

    /**
     * 批量创建排班
     */
    @PostMapping("/batch")
    public Result<?> batchCreateSchedule(@RequestParam Long restaurantId,
                                          @RequestBody List<CreateScheduleRequest> requests) {
        List<Schedule> schedules = new java.util.ArrayList<>();
        for (CreateScheduleRequest req : requests) {
            Schedule schedule = new Schedule();
            schedule.setRestaurantId(restaurantId);
            schedule.setAdminUserId(req.getAdminUserId());
            schedule.setScheduleDate(req.getScheduleDate());
            schedule.setShift(req.getShift());
            schedule.setStartTime(req.getStartTime());
            schedule.setEndTime(req.getEndTime());
            schedule.setRemark(req.getRemark());
            schedules.add(schedule);
        }

        List<Schedule> result = scheduleService.batchCreateSchedule(schedules);
        return Result.ok(result);
    }

    /**
     * 上班打卡
     */
    @Data
    public static class ClockInRequest {
        @NotNull(message = "员工ID不能为空")
        private Long adminUserId;

        @NotNull(message = "餐厅ID不能为空")
        private Long restaurantId;

        private Long scheduleId;
    }

    @PostMapping("/clock-in")
    public Result<?> clockIn(@RequestBody ClockInRequest req) {
        Attendance result = scheduleService.clockIn(req.getAdminUserId(), req.getRestaurantId(), req.getScheduleId());
        return Result.ok(result);
    }

    /**
     * 下班打卡
     */
    @PostMapping("/clock-out")
    public Result<?> clockOut(@RequestParam Long adminUserId) {
        Attendance result = scheduleService.clockOut(adminUserId);
        return Result.ok(result);
    }

    /**
     * 获取考勤记录
     */
    @GetMapping("/attendance")
    public Result<?> getAttendances(@RequestParam Long restaurantId,
                                     @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
                                     @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        List<Attendance> result = scheduleService.getAttendances(restaurantId, startDate, endDate);
        return Result.ok(result);
    }

    /**
     * 获取员工考勤记录
     */
    @GetMapping("/attendance/user/{adminUserId}")
    public Result<?> getUserAttendances(@PathVariable Long adminUserId,
                                         @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
                                         @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        List<Attendance> result = scheduleService.getUserAttendances(adminUserId, startDate, endDate);
        return Result.ok(result);
    }

    /**
     * 获取考勤统计
     */
    @GetMapping("/attendance/stats")
    public Result<?> getAttendanceStats(@RequestParam Long restaurantId,
                                         @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
                                         @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        Map<String, Object> result = scheduleService.getAttendanceStats(restaurantId, startDate, endDate);
        return Result.ok(result);
    }
}
