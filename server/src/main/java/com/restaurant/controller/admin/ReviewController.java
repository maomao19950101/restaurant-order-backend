package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.service.ReviewService;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 管理端评价控制器
 */
@RestController
@RequestMapping("/api/admin/review")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    /**
     * 获取餐厅评价列表
     */
    @GetMapping
    public Result<?> getRestaurantReviews(@RequestParam Long restaurantId,
                                           @RequestParam(required = false) Integer rating,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "10") int size) {
        Map<String, Object> result = reviewService.getRestaurantReviews(restaurantId, rating, page, size);
        return Result.ok(result);
    }

    /**
     * 获取评价统计
     */
    @GetMapping("/stats")
    public Result<?> getReviewStats(@RequestParam Long restaurantId) {
        Map<String, Object> result = reviewService.getReviewStats(restaurantId);
        return Result.ok(result);
    }

    /**
     * 回复评价
     */
    @Data
    public static class ReplyRequest {
        @NotEmpty(message = "回复内容不能为空")
        private String content;
    }

    @PostMapping("/{id}/reply")
    public Result<?> replyReview(@PathVariable Long id, @RequestBody ReplyRequest req) {
        Map<String, Object> result = reviewService.replyReview(id, req.getContent());
        return Result.ok(result);
    }

    /**
     * 更新评价状态（显示/隐藏）
     */
    @Data
    public static class StatusRequest {
        private Integer status;
    }

    @PutMapping("/{id}/status")
    public Result<?> updateReviewStatus(@PathVariable Long id, @RequestBody StatusRequest req) {
        reviewService.updateReviewStatus(id, req.getStatus());
        return Result.ok("状态更新成功");
    }
}
