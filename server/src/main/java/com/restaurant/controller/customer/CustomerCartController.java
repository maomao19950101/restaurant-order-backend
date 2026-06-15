package com.restaurant.controller.customer;

import com.restaurant.common.Result;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/customer/cart")
public class CustomerCartController {

    @GetMapping("/remarks")
    public Result<?> remarks(@RequestParam Long restaurantId) {
        return Result.ok(List.of("不要辣", "少盐", "多放葱", "不要香菜", "打包带走"));
    }

    @GetMapping("/tips")
    public Result<?> tips(@RequestParam Long restaurantId, @RequestParam(defaultValue = "0") double cartAmount) {
        if (cartAmount >= 30) {
            return Result.ok(Map.of("tip", "已满30元，可享免配送费", "type", "free_delivery"));
        } else if (cartAmount >= 20) {
            return Result.ok(Map.of("tip", "再买" + String.format("%.1f", 30 - cartAmount) + "元免配送费", "type", "near_threshold"));
        }
        return Result.ok(Map.of("tip", "起送价20元", "type", "min_order"));
    }

    @GetMapping("/reductions")
    public Result<?> reductions(@RequestParam Long restaurantId) {
        return Result.ok(List.of(
                Map.of("threshold", 50, "reduction", 5, "description", "满50减5"),
                Map.of("threshold", 100, "reduction", 15, "description", "满100减15")));
    }
}
