package com.restaurant.controller.customer;

import com.restaurant.common.Result;
import com.restaurant.service.CouponService;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 顾客端优惠券控制器
 */
@RestController
@RequestMapping("/api/customer/coupon")
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;

    /**
     * 获取可领取的优惠券列表
     */
    @GetMapping("/available")
    public Result<?> getAvailableCoupons(@RequestParam Long restaurantId,
                                          @RequestParam Long memberId) {
        List<Map<String, Object>> result = couponService.getAvailableCoupons(restaurantId, memberId);
        return Result.ok(result);
    }

    /**
     * 领取优惠券
     */
    @Data
    public static class ReceiveRequest {
        @NotNull(message = "优惠券ID不能为空")
        private Long templateId;

        @NotNull(message = "会员ID不能为空")
        private Long memberId;

        @NotNull(message = "餐厅ID不能为空")
        private Long restaurantId;
    }

    @PostMapping("/receive")
    public Result<?> receiveCoupon(@RequestBody ReceiveRequest req) {
        Map<String, Object> result = couponService.receiveCoupon(
                req.getTemplateId(),
                req.getMemberId(),
                req.getRestaurantId()
        );
        return Result.ok(result);
    }

    /**
     * 获取用户优惠券列表
     */
    @GetMapping("/list")
    public Result<?> getUserCoupons(@RequestParam Long memberId,
                                     @RequestParam(required = false) Integer status) {
        List<Map<String, Object>> result = couponService.getUserCoupons(memberId, status);
        return Result.ok(result);
    }

    /**
     * 获取用户可用优惠券数量
     */
    @GetMapping("/count")
    public Result<?> getAvailableCouponCount(@RequestParam Long memberId) {
        int count = couponService.getAvailableCouponCount(memberId);
        return Result.ok(Map.of("count", count));
    }
}
