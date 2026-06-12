package com.restaurant.controller.customer;

import com.restaurant.common.Result;
import com.restaurant.entity.CommonRemark;
import com.restaurant.service.RestaurantConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 购物车提示控制器 - 常用备注、凑单提示
 */
@RestController
@RequestMapping("/api/customer/cart")
@RequiredArgsConstructor
public class CartTipController {

    private final RestaurantConfigService configService;

    /**
     * 获取常用备注
     */
    @GetMapping("/remarks")
    public Result<?> getCommonRemarks(@RequestParam Long restaurantId) {
        List<CommonRemark> remarks = configService.getCommonRemarks(restaurantId);
        return Result.ok(remarks);
    }

    /**
     * 获取凑单提示
     */
    @GetMapping("/tips")
    public Result<?> getCartTips(@RequestParam Long restaurantId,
                                  @RequestParam BigDecimal cartAmount) {
        Map<String, Object> tips = configService.calculateCartTips(restaurantId, cartAmount);
        return Result.ok(tips);
    }

    /**
     * 获取满减规则
     */
    @GetMapping("/reductions")
    public Result<?> getFullReductionRules(@RequestParam Long restaurantId) {
        return Result.ok(configService.getFullReductionRules(restaurantId));
    }
}
