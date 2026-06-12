package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.entity.PlatformConfig;
import com.restaurant.entity.PlatformOrder;
import com.restaurant.service.PlatformService;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 外卖平台管理控制器
 */
@RestController
@RequestMapping("/api/admin/platform")
@RequiredArgsConstructor
public class PlatformController {

    private final PlatformService platformService;

    /**
     * 获取平台配置列表
     */
    @GetMapping("/configs")
    public Result<?> getPlatformConfigs(@RequestParam Long restaurantId) {
        List<PlatformConfig> result = platformService.getPlatformConfigs(restaurantId);
        return Result.ok(result);
    }

    /**
     * 获取单个平台配置
     */
    @GetMapping("/config")
    public Result<?> getPlatformConfig(@RequestParam Long restaurantId,
                                        @RequestParam String platform) {
        PlatformConfig result = platformService.getPlatformConfig(restaurantId, platform);
        return Result.ok(result);
    }

    /**
     * 保存平台配置
     */
    @PostMapping("/config")
    public Result<?> savePlatformConfig(@RequestBody PlatformConfig config) {
        platformService.savePlatformConfig(config);
        return Result.ok("保存成功");
    }

    /**
     * 获取外卖订单列表
     */
    @GetMapping("/orders")
    public Result<?> getPlatformOrders(@RequestParam Long restaurantId,
                                        @RequestParam(required = false) String platform,
                                        @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "10") int size) {
        List<PlatformOrder> result = platformService.getPlatformOrders(restaurantId, platform, page, size);
        return Result.ok(result);
    }

    /**
     * 接单
     */
    @PostMapping("/order/accept")
    public Result<?> acceptOrder(@RequestParam Long restaurantId,
                                  @RequestParam String platform,
                                  @RequestParam String platformOrderId) {
        platformService.acceptOrder(restaurantId, platform, platformOrderId);
        return Result.ok("接单成功");
    }

    /**
     * 拒单
     */
    @Data
    public static class RejectRequest {
        @NotEmpty(message = "平台不能为空")
        private String platform;

        @NotEmpty(message = "订单号不能为空")
        private String platformOrderId;

        private String reason;
    }

    @PostMapping("/order/reject")
    public Result<?> rejectOrder(@RequestParam Long restaurantId,
                                  @RequestBody RejectRequest req) {
        platformService.rejectOrder(restaurantId, req.getPlatform(), req.getPlatformOrderId(), req.getReason());
        return Result.ok("拒单成功");
    }

    /**
     * 刷新Token
     */
    @PostMapping("/refresh-token")
    public Result<?> refreshToken(@RequestParam Long restaurantId,
                                   @RequestParam String platform) {
        platformService.refreshToken(restaurantId, platform);
        return Result.ok("刷新成功");
    }
}
