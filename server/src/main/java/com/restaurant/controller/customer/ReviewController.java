package com.restaurant.controller.customer;

import com.restaurant.common.Result;
import com.restaurant.service.ReviewService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 顾客端评价控制器
 */
@RestController
@RequestMapping("/api/customer/review")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    /**
     * 提交评价
     */
    @Data
    public static class SubmitReviewRequest {
        @NotEmpty(message = "订单号不能为空")
        private String orderNo;

        @NotEmpty(message = "用户标识不能为空")
        private String openid;

        @NotNull(message = "评分不能为空")
        @Min(value = 1, message = "评分最小为1")
        @Max(value = 5, message = "评分最大为5")
        private Integer rating;

        private String content;
        private List<String> tags;
        private List<String> imageUrls;
        private Boolean isAnonymous;
    }

    @PostMapping
    public Result<?> submitReview(@RequestBody SubmitReviewRequest req) {
        Map<String, Object> result = reviewService.submitReview(
                req.getOrderNo(),
                req.getOpenid(),
                req.getRating(),
                req.getContent(),
                req.getTags(),
                req.getImageUrls(),
                req.getIsAnonymous()
        );
        return Result.ok(result);
    }

    /**
     * 获取订单评价
     */
    @GetMapping("/order/{orderNo}")
    public Result<?> getOrderReview(@PathVariable String orderNo) {
        Map<String, Object> result = reviewService.getOrderReview(orderNo);
        return Result.ok(result);
    }

    /**
     * 检查订单是否已评价
     */
    @GetMapping("/check/{orderNo}")
    public Result<?> checkReviewed(@PathVariable String orderNo) {
        boolean reviewed = reviewService.isReviewed(orderNo);
        return Result.ok(Map.of("reviewed", reviewed));
    }

    /**
     * 获取用户评价列表
     */
    @GetMapping("/list")
    public Result<?> getUserReviews(@RequestParam String openid,
                                     @RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "10") int size) {
        List<Map<String, Object>> result = reviewService.getUserReviews(openid, page, size);
        return Result.ok(result);
    }
}
