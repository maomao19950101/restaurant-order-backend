package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.Review;
import com.restaurant.mapper.ReviewMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/admin/review")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPER_ADMIN')")
public class AdminReviewController {

    private final ReviewMapper reviewMapper;

    @GetMapping
    public Result<?> list(@RequestParam Long restaurantId,
                          @RequestParam(required = false) Integer rating,
                          @RequestParam(defaultValue = "1") int page,
                          @RequestParam(defaultValue = "20") int size) {
        Page<Review> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<Review> wrapper = new LambdaQueryWrapper<Review>()
                .eq(Review::getRestaurantId, restaurantId)
                .orderByDesc(Review::getCreatedAt);
        if (rating != null) wrapper.eq(Review::getRating, rating);
        return Result.ok(reviewMapper.selectPage(pageParam, wrapper));
    }

    @GetMapping("/stats")
    public Result<?> stats(@RequestParam Long restaurantId) {
        List<Review> reviews = reviewMapper.selectList(
                new LambdaQueryWrapper<Review>().eq(Review::getRestaurantId, restaurantId));

        long total = reviews.size();
        double avgRating = reviews.stream().mapToInt(Review::getRating).average().orElse(0);
        Map<Integer, Long> distribution = new LinkedHashMap<>();
        for (int i = 5; i >= 1; i--) {
            final int r = i;
            distribution.put(i, reviews.stream().filter(rev -> rev.getRating() == r).count());
        }

        return Result.ok(Map.of(
                "totalReviews", total,
                "averageRating", Math.round(avgRating * 10) / 10.0,
                "distribution", distribution));
    }

    @PostMapping("/{id}/reply")
    public Result<?> reply(@PathVariable Long id, @RequestBody Map<String, String> req) {
        Review review = reviewMapper.selectById(id);
        if (review == null) throw new BusinessException("评价不存在");
        review.setReply(req.get("content"));
        review.setReplyTime(LocalDateTime.now());
        reviewMapper.updateById(review);
        return Result.ok();
    }

    @PutMapping("/{id}/status")
    public Result<?> updateStatus(@PathVariable Long id, @RequestBody Map<String, Integer> req) {
        Review review = reviewMapper.selectById(id);
        if (review == null) throw new BusinessException("评价不存在");
        review.setStatus(req.get("status"));
        reviewMapper.updateById(review);
        return Result.ok();
    }
}
