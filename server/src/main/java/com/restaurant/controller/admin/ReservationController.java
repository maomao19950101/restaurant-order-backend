package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.entity.Reservation;
import com.restaurant.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 管理端预约控制器
 */
@Tag(name = "管理端-预约管理", description = "预约管理相关接口")
@RestController
@RequestMapping("/api/admin/reservation")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    /**
     * 获取餐厅预约列表
     */
    @Operation(summary = "获取预约列表", description = "获取餐厅的预约列表，支持按状态和时间筛选")
    @GetMapping("/list")
    public Result<?> getReservations(@RequestParam Long restaurantId,
                                      @RequestParam(required = false) Integer status,
                                      @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDateTime startDate,
                                      @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDateTime endDate) {
        List<Reservation> reservations = reservationService.getRestaurantReservations(restaurantId, status, startDate, endDate);
        return Result.ok(reservations);
    }

    /**
     * 获取预约详情
     */
    @Operation(summary = "获取预约详情", description = "根据预约ID获取详情")
    @GetMapping("/{id}")
    public Result<?> getReservation(@PathVariable Long id) {
        Reservation reservation = reservationService.getReservation(id);
        return Result.ok(reservation);
    }

    /**
     * 确认预约
     */
    @Operation(summary = "确认预约", description = "确认待处理的预约")
    @PutMapping("/{id}/confirm")
    public Result<?> confirmReservation(@PathVariable Long id) {
        Reservation reservation = reservationService.confirmReservation(id);
        return Result.ok(reservation);
    }

    /**
     * 取消预约
     */
    @Operation(summary = "取消预约", description = "取消预约并记录原因")
    @PutMapping("/{id}/cancel")
    public Result<?> cancelReservation(@PathVariable Long id,
                                        @RequestParam(required = false) String reason) {
        Reservation reservation = reservationService.cancelReservation(id, reason);
        return Result.ok(reservation);
    }

    /**
     * 完成预约
     */
    @Operation(summary = "完成预约", description = "标记预约为已完成状态")
    @PutMapping("/{id}/complete")
    public Result<?> completeReservation(@PathVariable Long id) {
        Reservation reservation = reservationService.completeReservation(id);
        return Result.ok(reservation);
    }

    /**
     * 获取预约统计
     */
    @Operation(summary = "获取预约统计", description = "获取今日预约统计数据")
    @GetMapping("/stats")
    public Result<?> getStats(@RequestParam Long restaurantId) {
        Map<String, Object> stats = reservationService.getReservationStats(restaurantId);
        return Result.ok(stats);
    }

    /**
     * 自动分配桌台
     */
    @Operation(summary = "自动分配桌台", description = "根据用餐人数和时间自动分配合适的桌台")
    @PostMapping("/auto-assign")
    public Result<?> autoAssignTable(@RequestParam Long restaurantId,
                                      @RequestParam Integer partySize,
                                      @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm") LocalDateTime reservationTime) {
        var table = reservationService.autoAssignTable(restaurantId, partySize, reservationTime);
        if (table != null) {
            return Result.ok(table);
        } else {
            return Result.error("没有合适的桌台");
        }
    }
}
