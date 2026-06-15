package com.restaurant.controller.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.Coupon;
import com.restaurant.entity.UserCoupon;
import com.restaurant.mapper.CouponMapper;
import com.restaurant.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/customer/coupon")
@RequiredArgsConstructor
public class CustomerCouponController {

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;

    @GetMapping("/available")
    public Result<?> available(@RequestParam Long restaurantId, @RequestParam Long memberId) {
        List<Coupon> coupons = couponMapper.selectList(
                new LambdaQueryWrapper<Coupon>()
                        .eq(Coupon::getRestaurantId, restaurantId)
                        .eq(Coupon::getStatus, 1)
                        .lt(Coupon::getUsedCount, Coupon::getTotalCount)
                        .le(Coupon::getStartTime, LocalDateTime.now())
                        .ge(Coupon::getEndTime, LocalDateTime.now()));
        return Result.ok(coupons);
    }

    @PostMapping("/receive")
    public Result<?> receive(@RequestBody UserCoupon req) {
        Coupon coupon = couponMapper.selectById(req.getCouponId());
        if (coupon == null) throw new BusinessException("优惠券不存在");
        if (coupon.getUsedCount() >= coupon.getTotalCount()) throw new BusinessException("优惠券已领完");

        Long alreadyGot = userCouponMapper.selectCount(
                new LambdaQueryWrapper<UserCoupon>()
                        .eq(UserCoupon::getCouponId, req.getCouponId())
                        .eq(UserCoupon::getOpenid, req.getOpenid()));
        if (alreadyGot > 0) throw new BusinessException("已领取过该优惠券");

        req.setStatus(0);
        req.setCreatedAt(LocalDateTime.now());
        userCouponMapper.insert(req);

        coupon.setUsedCount(coupon.getUsedCount() + 1);
        couponMapper.updateById(coupon);

        return Result.ok(req);
    }

    @GetMapping("/list")
    public Result<?> list(@RequestParam String openid,
                          @RequestParam(required = false) Integer status,
                          @RequestParam(defaultValue = "1") int page,
                          @RequestParam(defaultValue = "20") int size) {
        LambdaQueryWrapper<UserCoupon> wrapper = new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getOpenid, openid)
                .orderByDesc(UserCoupon::getCreatedAt);
        if (status != null) wrapper.eq(UserCoupon::getStatus, status);
        return Result.ok(userCouponMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size), wrapper));
    }

    @GetMapping("/count")
    public Result<?> count(@RequestParam Long memberId) {
        Long count = userCouponMapper.selectCount(
                new LambdaQueryWrapper<UserCoupon>().eq(UserCoupon::getStatus, 0));
        return Result.ok(Map.of("count", count));
    }
}
