package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.service.RestaurantConfigService;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 餐厅配置管理控制器
 */
@RestController
@RequestMapping("/api/admin/config")
@RequiredArgsConstructor
public class ConfigController {

    private final RestaurantConfigService configService;

    /**
     * 获取常用备注列表
     */
    @GetMapping("/remarks")
    public Result<?> getCommonRemarks(@RequestParam Long restaurantId) {
        return Result.ok(configService.getCommonRemarks(restaurantId));
    }

    /**
     * 保存常用备注
     */
    @Data
    public static class SaveRemarksRequest {
        private List<String> remarks;
    }

    @PostMapping("/remarks")
    public Result<?> saveCommonRemarks(@RequestParam Long restaurantId,
                                        @RequestBody SaveRemarksRequest req) {
        configService.saveCommonRemarks(restaurantId, req.getRemarks());
        return Result.ok("保存成功");
    }

    /**
     * 获取餐厅配置
     */
    @GetMapping("/all")
    public Result<?> getAllConfigs(@RequestParam Long restaurantId) {
        return Result.ok(configService.getRestaurantConfigs(restaurantId));
    }

    /**
     * 保存餐厅配置
     */
    @Data
    public static class SaveConfigRequest {
        @NotEmpty(message = "配置键不能为空")
        private String configKey;
        private String configValue;
        private String description;
    }

    @PostMapping("/save")
    public Result<?> saveConfig(@RequestParam Long restaurantId,
                                 @RequestBody SaveConfigRequest req) {
        configService.saveRestaurantConfig(restaurantId, req.getConfigKey(), req.getConfigValue(), req.getDescription());
        return Result.ok("保存成功");
    }

    /**
     * 获取满减规则
     */
    @GetMapping("/reductions")
    public Result<?> getFullReductionRules(@RequestParam Long restaurantId) {
        return Result.ok(configService.getFullReductionRules(restaurantId));
    }
}
