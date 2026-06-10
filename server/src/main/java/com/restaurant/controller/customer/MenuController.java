package com.restaurant.controller.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.Result;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/customer/menu")
@RequiredArgsConstructor
public class MenuController {

    private final CategoryMapper categoryMapper;
    private final DishMapper dishMapper;
    private final DishSpecMapper dishSpecMapper;

    @GetMapping
    public Result<?> getMenu(@RequestParam Long restaurantId) {
        List<Category> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<Category>()
                        .eq(Category::getRestaurantId, restaurantId)
                        .eq(Category::getStatus, 1)
                        .orderByAsc(Category::getSortOrder));

        List<Dish> dishes = dishMapper.selectList(
                new LambdaQueryWrapper<Dish>()
                        .eq(Dish::getRestaurantId, restaurantId)
                        .eq(Dish::getStatus, 1)
                        .orderByAsc(Dish::getSortOrder));

        Set<Long> dishIds = dishes.stream().map(Dish::getId).collect(Collectors.toSet());
        List<DishSpec> specs = dishIds.isEmpty() ? new ArrayList<>() :
                dishSpecMapper.selectList(
                        new LambdaQueryWrapper<DishSpec>()
                                .in(DishSpec::getDishId, dishIds)
                                .orderByAsc(DishSpec::getSortOrder));

        Map<Long, List<DishSpec>> specMap = specs.stream()
                .collect(Collectors.groupingBy(DishSpec::getDishId));
        Map<Long, List<Dish>> dishMap = dishes.stream()
                .collect(Collectors.groupingBy(Dish::getCategoryId));

        List<Map<String, Object>> result = new ArrayList<>();
        for (Category cat : categories) {
            Map<String, Object> catData = new LinkedHashMap<>();
            catData.put("id", cat.getId());
            catData.put("name", cat.getName());
            catData.put("icon", cat.getIcon());

            List<Map<String, Object>> dishList = new ArrayList<>();
            for (Dish dish : dishMap.getOrDefault(cat.getId(), Collections.emptyList())) {
                Map<String, Object> dishData = new LinkedHashMap<>();
                dishData.put("id", dish.getId());
                dishData.put("name", dish.getName());
                dishData.put("description", dish.getDescription());
                dishData.put("price", dish.getPrice());
                dishData.put("image", dish.getImage());
                dishData.put("stock", dish.getStock());
                dishData.put("sales", dish.getSales());
                dishData.put("specs", specMap.getOrDefault(dish.getId(), Collections.emptyList()));
                dishList.add(dishData);
            }
            catData.put("dishes", dishList);
            result.add(catData);
        }

        return Result.ok(result);
    }
}
