package com.restaurant.controller.customer;

import com.restaurant.common.Result;
import com.restaurant.service.RecommendService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 智能推荐控制器
 */
@RestController
@RequestMapping("/api/customer/recommend")
@RequiredArgsConstructor
public class RecommendController {

    private final RecommendService recommendService;

    /**
     * 获取个性化推荐
     */
    @GetMapping("/personal")
    public Result<?> getPersonalRecommendations(
            @RequestParam Long restaurantId,
            @RequestParam String openid,
            @RequestParam(defaultValue = "6") int limit) {
        List<Map<String, Object>> result = recommendService.getPersonalRecommendations(restaurantId, openid, limit);
        return Result.ok(result);
    }

    /**
     * 获取热门推荐
     */
    @GetMapping("/hot")
    public Result<?> getHotRecommendations(
            @RequestParam Long restaurantId,
            @RequestParam(defaultValue = "6") int limit) {
        List<Map<String, Object>> result = recommendService.getHotRecommendations(restaurantId, limit);
        return Result.ok(result);
    }

    /**
     * 获取时段推荐
     */
    @GetMapping("/time-based")
    public Result<?> getTimeBasedRecommendations(
            @RequestParam Long restaurantId,
            @RequestParam(defaultValue = "6") int limit) {
        List<Map<String, Object>> result = recommendService.getTimeBasedRecommendations(restaurantId, limit);
        return Result.ok(result);
    }

    /**
     * 获取新品推荐
     */
    @GetMapping("/new")
    public Result<?> getNewDishRecommendations(
            @RequestParam Long restaurantId,
            @RequestParam(defaultValue = "6") int limit) {
        List<Map<String, Object>> result = recommendService.getNewDishRecommendations(restaurantId, limit);
        return Result.ok(result);
    }

    /**
     * 获取搭配推荐
     */
    @PostMapping("/pairing")
    public Result<?> getPairingRecommendations(
            @RequestParam Long restaurantId,
            @RequestBody List<Long> cartDishIds,
            @RequestParam(defaultValue = "4") int limit) {
        List<Map<String, Object>> result = recommendService.getPairingRecommendations(restaurantId, cartDishIds, limit);
        return Result.ok(result);
    }
}
