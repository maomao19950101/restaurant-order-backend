package com.restaurant.controller.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.Review;
import com.restaurant.mapper.ReviewMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/customer/review")
@RequiredArgsConstructor
public class CustomerReviewController {

    private final ReviewMapper reviewMapper;

    @PostMapping
    public Result<?> submit(@RequestBody Review req) {
        if (req.getOrderId() == null) throw new BusinessException("订单ID不能为空");
        if (req.getRating() == null || req.getRating() < 1 || req.getRating() > 5) {
            throw new BusinessException("评分必须在1-5之间");
        }
        req.setStatus(1);
        reviewMapper.insert(req);
        return Result.ok(req);
    }

    @GetMapping("/order/{orderNo}")
    public Result<?> getByOrder(@PathVariable String orderNo) {
        Review review = reviewMapper.selectOne(
                new LambdaQueryWrapper<Review>().eq(Review::getOrderNo, orderNo));
        return Result.ok(review);
    }

    @GetMapping("/check/{orderNo}")
    public Result<?> checkReviewed(@PathVariable String orderNo) {
        Long count = reviewMapper.selectCount(
                new LambdaQueryWrapper<Review>().eq(Review::getOrderNo, orderNo));
        return Result.ok(Map.of("reviewed", count > 0));
    }

    @GetMapping("/list")
    public Result<?> list(@RequestParam String openid,
                          @RequestParam(defaultValue = "1") int page,
                          @RequestParam(defaultValue = "10") int size) {
        return Result.ok(reviewMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size),
                new LambdaQueryWrapper<Review>()
                        .eq(Review::getOpenid, openid)
                        .orderByDesc(Review::getCreatedAt)));
    }
}
