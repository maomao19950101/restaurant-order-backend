package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.Restaurant;
import com.restaurant.mapper.RestaurantMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/restaurant")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPER_ADMIN')")
public class AdminRestaurantController {

    private final RestaurantMapper restaurantMapper;

    @GetMapping("/{id}")
    public Result<?> get(@PathVariable Long id) {
        Restaurant restaurant = restaurantMapper.selectById(id);
        if (restaurant == null) throw new BusinessException("餐厅不存在");
        return Result.ok(restaurant);
    }

    @PutMapping("/{id}")
    public Result<?> update(@PathVariable Long id, @RequestBody Restaurant req) {
        Restaurant restaurant = restaurantMapper.selectById(id);
        if (restaurant == null) throw new BusinessException("餐厅不存在");
        if (req.getName() != null) restaurant.setName(req.getName());
        if (req.getAddress() != null) restaurant.setAddress(req.getAddress());
        if (req.getPhone() != null) restaurant.setPhone(req.getPhone());
        if (req.getLogo() != null) restaurant.setLogo(req.getLogo());
        if (req.getBusinessHours() != null) restaurant.setBusinessHours(req.getBusinessHours());
        if (req.getLatitude() != null) restaurant.setLatitude(req.getLatitude());
        if (req.getLongitude() != null) restaurant.setLongitude(req.getLongitude());
        restaurantMapper.updateById(restaurant);
        return Result.ok(restaurant);
    }
}
