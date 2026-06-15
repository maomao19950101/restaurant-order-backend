package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.Dish;
import com.restaurant.entity.DishSpec;
import com.restaurant.mapper.DishMapper;
import com.restaurant.mapper.DishSpecMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/admin/dish")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPER_ADMIN')")
public class AdminDishController {

    private final DishMapper dishMapper;
    private final DishSpecMapper dishSpecMapper;

    @GetMapping
    public Result<?> list(@RequestParam Long restaurantId,
                          @RequestParam(required = false) Long categoryId) {
        LambdaQueryWrapper<Dish> wrapper = new LambdaQueryWrapper<Dish>()
                .eq(Dish::getRestaurantId, restaurantId)
                .orderByAsc(Dish::getSortOrder);
        if (categoryId != null) wrapper.eq(Dish::getCategoryId, categoryId);
        return Result.ok(dishMapper.selectList(wrapper));
    }

    @GetMapping("/{id}")
    public Result<?> detail(@PathVariable Long id) {
        Dish dish = dishMapper.selectById(id);
        if (dish == null) throw new BusinessException("菜品不存在");
        List<DishSpec> specs = dishSpecMapper.selectList(
                new LambdaQueryWrapper<DishSpec>()
                        .eq(DishSpec::getDishId, id)
                        .orderByAsc(DishSpec::getSortOrder));
        return Result.ok(java.util.Map.of("dish", dish, "specs", specs));
    }

    @Data
    public static class DishRequest {
        private Long categoryId;
        private String name;
        private String description;
        private BigDecimal price;
        private String image;
        private Integer stock;
        private Integer sortOrder;
        private List<SpecReq> specs;
    }

    @Data
    public static class SpecReq {
        private String groupName;
        private String value;
        private BigDecimal priceDiff;
        private Integer sortOrder;
    }

    @PostMapping
    @Transactional
    public Result<?> create(@RequestParam Long restaurantId, @RequestBody DishRequest req) {
        Dish dish = new Dish();
        dish.setRestaurantId(restaurantId);
        dish.setCategoryId(req.getCategoryId());
        dish.setName(req.getName());
        dish.setDescription(req.getDescription());
        dish.setPrice(req.getPrice());
        dish.setImage(req.getImage());
        dish.setStock(req.getStock() != null ? req.getStock() : -1);
        dish.setSales(0);
        dish.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0);
        dish.setStatus(1);
        dishMapper.insert(dish);

        if (req.getSpecs() != null) {
            for (int i = 0; i < req.getSpecs().size(); i++) {
                SpecReq sr = req.getSpecs().get(i);
                DishSpec spec = new DishSpec();
                spec.setDishId(dish.getId());
                spec.setGroupName(sr.getGroupName());
                spec.setValue(sr.getValue());
                spec.setPriceDiff(sr.getPriceDiff() != null ? sr.getPriceDiff() : BigDecimal.ZERO);
                spec.setSortOrder(sr.getSortOrder() != null ? sr.getSortOrder() : i);
                dishSpecMapper.insert(spec);
            }
        }
        return Result.ok(dish);
    }

    @PutMapping("/{id}")
    @Transactional
    public Result<?> update(@PathVariable Long id, @RequestBody DishRequest req) {
        Dish dish = dishMapper.selectById(id);
        if (dish == null) throw new BusinessException("菜品不存在");
        dish.setCategoryId(req.getCategoryId());
        dish.setName(req.getName());
        dish.setDescription(req.getDescription());
        dish.setPrice(req.getPrice());
        dish.setImage(req.getImage());
        if (req.getStock() != null) dish.setStock(req.getStock());
        if (req.getSortOrder() != null) dish.setSortOrder(req.getSortOrder());
        dishMapper.updateById(dish);

        if (req.getSpecs() != null) {
            dishSpecMapper.delete(new LambdaQueryWrapper<DishSpec>().eq(DishSpec::getDishId, id));
            for (int i = 0; i < req.getSpecs().size(); i++) {
                SpecReq sr = req.getSpecs().get(i);
                DishSpec spec = new DishSpec();
                spec.setDishId(id);
                spec.setGroupName(sr.getGroupName());
                spec.setValue(sr.getValue());
                spec.setPriceDiff(sr.getPriceDiff() != null ? sr.getPriceDiff() : BigDecimal.ZERO);
                spec.setSortOrder(sr.getSortOrder() != null ? sr.getSortOrder() : i);
                dishSpecMapper.insert(spec);
            }
        }
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @Transactional
    public Result<?> delete(@PathVariable Long id) {
        dishMapper.deleteById(id);
        dishSpecMapper.delete(new LambdaQueryWrapper<DishSpec>().eq(DishSpec::getDishId, id));
        return Result.ok();
    }

    @PostMapping("/{id}/toggle")
    public Result<?> toggleStatus(@PathVariable Long id) {
        Dish dish = dishMapper.selectById(id);
        if (dish == null) throw new BusinessException("菜品不存在");
        dish.setStatus(dish.getStatus() == 1 ? 0 : 1);
        dishMapper.updateById(dish);
        return Result.ok(dish);
    }
}
