package com.restaurant.controller.customer;

import com.restaurant.common.Result;
import com.restaurant.entity.Reservation;
import com.restaurant.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 顾客端预约控制器
 */
@Tag(name = "顾客端-预约管理", description = "桌台预约相关接口")
@RestController
@RequestMapping("/api/customer/reservation")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    /**
     * 创建预约
     */
    @Data
    public static class CreateReservationRequest {
        @NotNull(message = "餐厅ID不能为空")
        private Long restaurantId;

        @NotEmpty(message = "姓名不能为空")
        private String customerName;

        @NotEmpty(message = "手机号不能为空")
        private String customerPhone;

        @NotNull(message = "用餐人数不能为空")
        private Integer partySize;

        @NotNull(message = "预约时间不能为空")
        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm")
        private LocalDateTime reservationTime;

        private Long tableId;
        private String openid;
        private String remark;
    }

    @Operation(summary = "创建预约", description = "创建桌台预约，可指定桌台或自动分配")
    @PostMapping
    public Result<?> createReservation(@RequestBody CreateReservationRequest req) {
        Reservation reservation = reservationService.createReservation(
                req.getRestaurantId(),
                req.getCustomerName(),
                req.getCustomerPhone(),
                req.getPartySize(),
                req.getReservationTime(),
                req.getTableId(),
                req.getOpenid(),
                req.getRemark()
        );
        return Result.ok(reservation);
    }

    /**
     * 查询预约详情
     */
    @Operation(summary = "查询预约详情", description = "根据预约ID查询预约详情")
    @GetMapping("/{id}")
    public Result<?> getReservation(@PathVariable Long id) {
        Reservation reservation = reservationService.getReservation(id);
        return Result.ok(reservation);
    }

    /**
     * 查询用户预约列表
     */
    @Operation(summary = "查询用户预约列表", description = "根据openid查询用户的预约列表")
    @GetMapping("/list")
    public Result<?> getUserReservations(@RequestParam String openid) {
        List<Reservation> reservations = reservationService.getUserReservations(openid);
        return Result.ok(reservations);
    }

    /**
     * 取消预约
     */
    @Data
    public static class CancelRequest {
        private String cancelReason;
    }

    @Operation(summary = "取消预约", description = "顾客取消预约")
    @PutMapping("/{id}/cancel")
    public Result<?> cancelReservation(@PathVariable Long id, @RequestBody(required = false) CancelRequest req) {
        String reason = req != null ? req.getCancelReason() : "顾客主动取消";
        Reservation reservation = reservationService.cancelReservation(id, reason);
        return Result.ok(reservation);
    }

    /**
     * 获取可用时间段
     */
    @Operation(summary = "获取可用时间段", description = "获取指定日期的可用预约时间段")
    @GetMapping("/available-slots")
    public Result<?> getAvailableSlots(@RequestParam Long restaurantId,
                                        @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDateTime date) {
        // 返回可用时间段（10:00-21:00，每小时一个时段）
        List<Map<String, Object>> slots = new java.util.ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (int hour = 10; hour <= 21; hour++) {
            LocalDateTime slotTime = date.toLocalDate().atTime(hour, 0);
            Map<String, Object> slot = new java.util.LinkedHashMap<>();
            slot.put("time", slotTime.toString());
            slot.put("label", String.format("%02d:00", hour));
            slot.put("available", slotTime.isAfter(now)); // 只有未来的时间段可用
            slots.add(slot);
        }
        return Result.ok(slots);
    }
}
