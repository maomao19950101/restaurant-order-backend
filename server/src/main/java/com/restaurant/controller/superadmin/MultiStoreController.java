package com.restaurant.controller.superadmin;

import com.restaurant.common.Result;
import com.restaurant.entity.Restaurant;
import com.restaurant.entity.RestaurantGroup;
import com.restaurant.service.MultiStoreService;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 多门店管理控制器（超级管理员）
 */
@RestController
@RequestMapping("/api/super/multi-store")
@RequiredArgsConstructor
public class MultiStoreController {

    private final MultiStoreService multiStoreService;

    /**
     * 获取集团列表
     */
    @GetMapping("/groups")
    public Result<?> getGroups() {
        List<RestaurantGroup> result = multiStoreService.getGroups();
        return Result.ok(result);
    }

    /**
     * 创建集团
     */
    @Data
    public static class CreateGroupRequest {
        @NotEmpty(message = "集团名称不能为空")
        private String name;

        private String logo;
        private String contactName;
        private String contactPhone;
    }

    @PostMapping("/group")
    public Result<?> createGroup(@RequestBody CreateGroupRequest req) {
        RestaurantGroup group = new RestaurantGroup();
        group.setName(req.getName());
        group.setLogo(req.getLogo());
        group.setContactName(req.getContactName());
        group.setContactPhone(req.getContactPhone());

        RestaurantGroup result = multiStoreService.createGroup(group);
        return Result.ok(result);
    }

    /**
     * 获取集团下的门店
     */
    @GetMapping("/group/{groupId}/restaurants")
    public Result<?> getGroupRestaurants(@PathVariable Long groupId) {
        List<Restaurant> result = multiStoreService.getGroupRestaurants(groupId);
        return Result.ok(result);
    }

    /**
     * 获取连锁报表
     */
    @GetMapping("/report")
    public Result<?> getChainReport(@RequestParam Long groupId,
                                     @RequestParam(defaultValue = "today") String period) {
        Map<String, Object> result = multiStoreService.getChainReport(groupId, period);
        return Result.ok(result);
    }

    /**
     * 门店对比
     */
    @PostMapping("/comparison")
    public Result<?> getStoreComparison(@RequestBody List<Long> restaurantIds,
                                         @RequestParam(defaultValue = "today") String period) {
        Map<String, Object> result = multiStoreService.getStoreComparison(restaurantIds, period);
        return Result.ok(result);
    }
}
