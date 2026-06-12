package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.entity.PosConfig;
import com.restaurant.service.PosService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 收银台管理控制器
 */
@RestController
@RequestMapping("/api/admin/pos")
@RequiredArgsConstructor
public class PosController {

    private final PosService posService;

    /**
     * 获取收银台配置
     */
    @GetMapping("/config")
    public Result<?> getPosConfig(@RequestParam Long restaurantId) {
        PosConfig result = posService.getPosConfig(restaurantId);
        return Result.ok(result);
    }

    /**
     * 保存收银台配置
     */
    @PostMapping("/config")
    public Result<?> savePosConfig(@RequestBody PosConfig config) {
        posService.savePosConfig(config);
        return Result.ok("保存成功");
    }

    /**
     * 生成小票
     */
    @GetMapping("/receipt/{orderId}")
    public Result<?> generateReceipt(@PathVariable Long orderId) {
        String receipt = posService.generateReceipt(orderId);
        return Result.ok(Map.of("receipt", receipt));
    }

    /**
     * 打印小票
     */
    @PostMapping("/print/{orderId}")
    public Result<?> printReceipt(@RequestParam Long restaurantId,
                                   @PathVariable Long orderId) {
        boolean success = posService.printReceipt(restaurantId, orderId);
        if (success) {
            return Result.ok("打印成功");
        } else {
            return Result.error("打印失败，请检查打印机配置");
        }
    }

    /**
     * 打开钱箱
     */
    @PostMapping("/cash-drawer/open")
    public Result<?> openCashDrawer(@RequestParam Long restaurantId) {
        boolean success = posService.openCashDrawer(restaurantId);
        if (success) {
            return Result.ok("钱箱已打开");
        } else {
            return Result.error("未配置钱箱");
        }
    }
}
