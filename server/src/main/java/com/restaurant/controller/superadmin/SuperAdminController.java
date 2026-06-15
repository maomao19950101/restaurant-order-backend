package com.restaurant.controller.superadmin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.AdminUser;
import com.restaurant.entity.Order;
import com.restaurant.entity.Restaurant;
import com.restaurant.entity.SuperAdmin;
import com.restaurant.mapper.AdminUserMapper;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.mapper.RestaurantMapper;
import com.restaurant.mapper.SuperAdminMapper;
import com.restaurant.security.JwtUtil;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/super")
@RequiredArgsConstructor
public class SuperAdminController {

    private final SuperAdminMapper superAdminMapper;
    private final RestaurantMapper restaurantMapper;
    private final AdminUserMapper adminUserMapper;
    private final OrderMapper orderMapper;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;

    @Data
    public static class LoginRequest {
        @NotBlank(message = "用户名不能为空")
        private String username;
        @NotBlank(message = "密码不能为空")
        private String password;
    }

    @PostMapping("/login")
    public Result<?> login(@Valid @RequestBody LoginRequest req) {
        SuperAdmin admin = superAdminMapper.selectOne(
                new LambdaQueryWrapper<SuperAdmin>()
                        .eq(SuperAdmin::getUsername, req.getUsername())
                        .eq(SuperAdmin::getStatus, 1));

        if (admin == null) {
            throw new BusinessException("用户不存在或已禁用");
        }

        if (!passwordEncoder.matches(req.getPassword(), admin.getPassword())) {
            throw new BusinessException("密码错误");
        }

        String token = jwtUtil.generateToken(admin.getId(), admin.getUsername(), "super_admin", null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", token);
        result.put("username", admin.getUsername());
        result.put("nickname", admin.getNickname());
        result.put("role", admin.getRole());
        return Result.ok(result);
    }

    @GetMapping("/restaurants")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<?> listRestaurants() {
        List<Restaurant> list = restaurantMapper.selectList(
                new LambdaQueryWrapper<Restaurant>().orderByDesc(Restaurant::getId));
        return Result.ok(list);
    }

    @Data
    public static class RestaurantRequest {
        private String name;
        private String address;
        private String phone;
        private String logo;
        private String businessHours;
        private Integer status;
    }

    @PostMapping("/restaurants")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<?> createRestaurant(@RequestBody RestaurantRequest req) {
        Restaurant r = new Restaurant();
        r.setName(req.getName());
        r.setAddress(req.getAddress());
        r.setPhone(req.getPhone());
        r.setLogo(req.getLogo());
        r.setBusinessHours(req.getBusinessHours());
        r.setStatus(req.getStatus() != null ? req.getStatus() : 1);
        restaurantMapper.insert(r);
        return Result.ok(r);
    }

    @PutMapping("/restaurants/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<?> updateRestaurant(@PathVariable Long id, @RequestBody RestaurantRequest req) {
        Restaurant r = restaurantMapper.selectById(id);
        if (r == null) throw new BusinessException("餐厅不存在");
        if (req.getName() != null) r.setName(req.getName());
        if (req.getAddress() != null) r.setAddress(req.getAddress());
        if (req.getPhone() != null) r.setPhone(req.getPhone());
        if (req.getLogo() != null) r.setLogo(req.getLogo());
        if (req.getBusinessHours() != null) r.setBusinessHours(req.getBusinessHours());
        if (req.getStatus() != null) r.setStatus(req.getStatus());
        restaurantMapper.updateById(r);
        return Result.ok(r);
    }

    @DeleteMapping("/restaurants/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<?> deleteRestaurant(@PathVariable Long id) {
        Long adminCount = adminUserMapper.selectCount(
                new LambdaQueryWrapper<AdminUser>().eq(AdminUser::getRestaurantId, id));
        if (adminCount > 0) {
            throw new BusinessException("该餐厅下还有管理员，请先删除管理员");
        }
        restaurantMapper.deleteById(id);
        return Result.ok();
    }

    @GetMapping("/admins")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<?> listAdmins(@RequestParam(required = false) Long restaurantId) {
        LambdaQueryWrapper<AdminUser> wrapper = new LambdaQueryWrapper<>();
        if (restaurantId != null) {
            wrapper.eq(AdminUser::getRestaurantId, restaurantId);
        }
        List<AdminUser> admins = adminUserMapper.selectList(wrapper.orderByDesc(AdminUser::getId));

        Map<Long, String> restaurantMap = restaurantMapper.selectList(null)
                .stream().collect(Collectors.toMap(Restaurant::getId, Restaurant::getName));

        List<Map<String, Object>> result = new ArrayList<>();
        for (AdminUser a : admins) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", a.getId());
            item.put("username", a.getUsername());
            item.put("role", a.getRole());
            item.put("status", a.getStatus());
            item.put("restaurantId", a.getRestaurantId());
            item.put("restaurantName", restaurantMap.getOrDefault(a.getRestaurantId(), "未知"));
            item.put("createdAt", a.getCreatedAt());
            result.add(item);
        }
        return Result.ok(result);
    }

    @Data
    public static class AdminRequest {
        private Long restaurantId;
        private String username;
        private String password;
        private String role;
        private Integer status;
    }

    @PostMapping("/admins")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<?> createAdmin(@RequestBody AdminRequest req) {
        Long count = adminUserMapper.selectCount(
                new LambdaQueryWrapper<AdminUser>().eq(AdminUser::getUsername, req.getUsername()));
        if (count > 0) {
            throw new BusinessException("用户名已存在");
        }

        AdminUser admin = new AdminUser();
        admin.setRestaurantId(req.getRestaurantId());
        admin.setUsername(req.getUsername());
        admin.setPassword(passwordEncoder.encode(req.getPassword()));
        admin.setRole(req.getRole() != null ? req.getRole() : "admin");
        admin.setStatus(req.getStatus() != null ? req.getStatus() : 1);
        adminUserMapper.insert(admin);
        return Result.ok(admin);
    }

    @PutMapping("/admins/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<?> updateAdmin(@PathVariable Long id, @RequestBody AdminRequest req) {
        AdminUser admin = adminUserMapper.selectById(id);
        if (admin == null) throw new BusinessException("管理员不存在");
        if (req.getRestaurantId() != null) admin.setRestaurantId(req.getRestaurantId());
        if (req.getRole() != null) admin.setRole(req.getRole());
        if (req.getStatus() != null) admin.setStatus(req.getStatus());
        if (req.getPassword() != null && !req.getPassword().isEmpty()) {
            admin.setPassword(passwordEncoder.encode(req.getPassword()));
        }
        adminUserMapper.updateById(admin);
        return Result.ok(admin);
    }

    @DeleteMapping("/admins/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<?> deleteAdmin(@PathVariable Long id) {
        adminUserMapper.deleteById(id);
        return Result.ok();
    }

    @GetMapping("/stats")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<?> getStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalRestaurants", restaurantMapper.selectCount(null));
        stats.put("activeRestaurants", restaurantMapper.selectCount(
                new LambdaQueryWrapper<Restaurant>().eq(Restaurant::getStatus, 1)));
        stats.put("totalAdmins", adminUserMapper.selectCount(null));

        Long totalOrders = orderMapper.selectCount(null);
        stats.put("totalOrders", totalOrders);

        Long todayOrders = orderMapper.selectCount(
                new LambdaQueryWrapper<Order>().apply("DATE(created_at) = CURDATE()"));
        stats.put("todayOrders", todayOrders);

        List<Order> paidOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>().eq(Order::getPaid, 1));
        BigDecimal totalRevenue = paidOrders.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        stats.put("totalRevenue", totalRevenue);

        return Result.ok(stats);
    }
}
