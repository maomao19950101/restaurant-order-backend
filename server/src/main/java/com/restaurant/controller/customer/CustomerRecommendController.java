package com.restaurant.controller.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.Result;
import com.restaurant.entity.Dish;
import com.restaurant.mapper.DishMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/customer/recommend")
@RequiredArgsConstructor
public class CustomerRecommendController {

    private final DishMapper dishMapper;

    @GetMapping("/hot")
    public Result<?> hot(@RequestParam Long restaurantId, @RequestParam(defaultValue = "6") int limit) {
        List<Dish> dishes = dishMapper.selectList(
                new LambdaQueryWrapper<Dish>()
                        .eq(Dish::getRestaurantId, restaurantId)
                        .eq(Dish::getStatus, 1)
                        .orderByDesc(Dish::getSales)
                        .last("LIMIT " + limit));
        return Result.ok(dishes);
    }

    @GetMapping("/new")
    public Result<?> newDishes(@RequestParam Long restaurantId, @RequestParam(defaultValue = "6") int limit) {
        List<Dish> dishes = dishMapper.selectList(
                new LambdaQueryWrapper<Dish>()
                        .eq(Dish::getRestaurantId, restaurantId)
                        .eq(Dish::getStatus, 1)
                        .orderByDesc(Dish::getId)
                        .last("LIMIT " + limit));
        return Result.ok(dishes);
    }

    @GetMapping("/personal")
    public Result<?> personal(@RequestParam Long restaurantId, @RequestParam String openid,
                               @RequestParam(defaultValue = "6") int limit) {
        return hot(restaurantId, limit);
    }

    @GetMapping("/time-based")
    public Result<?> timeBased(@RequestParam Long restaurantId, @RequestParam(defaultValue = "6") int limit) {
        return hot(restaurantId, limit);
    }

    @PostMapping("/pairing")
    public Result<?> pairing(@RequestParam Long restaurantId, @RequestBody List<Long> cartDishIds,
                              @RequestParam(defaultValue = "4") int limit) {
        List<Dish> dishes = dishMapper.selectList(
                new LambdaQueryWrapper<Dish>()
                        .eq(Dish::getRestaurantId, restaurantId)
                        .eq(Dish::getStatus, 1)
                        .notIn(Dish::getId, cartDishIds)
                        .orderByDesc(Dish::getSales)
                        .last("LIMIT " + limit));
        return Result.ok(dishes);
    }
}
