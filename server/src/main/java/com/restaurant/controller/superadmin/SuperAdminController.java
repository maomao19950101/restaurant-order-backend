package com.restaurant.controller.superadmin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.JwtUtil;
import com.restaurant.common.Result;
import com.restaurant.entity.AdminUser;
import com.restaurant.entity.Restaurant;
import com.restaurant.entity.SuperAdmin;
import com.restaurant.mapper.AdminUserMapper;
import com.restaurant.mapper.RestaurantMapper;
import com.restaurant.mapper.SuperAdminMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/super")
@RequiredArgsConstructor
public class SuperAdminController {

    private final SuperAdminMapper superAdminMapper;
    private final RestaurantMapper restaurantMapper;
    private final AdminUserMapper adminUserMapper;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;

    // ========== 登录 ==========
    @Data
    public static class LoginRequest {
        private String username;
        private String password;
    }

    @PostMapping("/login")
    public Result<?> login(@RequestBody LoginRequest req) {
        if (req.getUsername() == null || req.getPassword() == null) {
            throw new BusinessException("请输入用户名和密码");
        }

        SuperAdmin admin = superAdminMapper.selectOne(
                new LambdaQueryWrapper<SuperAdmin>()
                        .eq(SuperAdmin::getUsername, req.getUsername())
                        .eq(SuperAdmin::getStatus, 1));

        if (admin == null) {
            throw new BusinessException("用户不存在或已禁用");
        }

        // 使用BCrypt验证密码
        if (!passwordEncoder.matches(req.getPassword(), admin.getPassword())) {
            throw new BusinessException("密码错误");
        }

        // 生成真正的JWT Token
        String token = jwtUtil.generateToken(
                admin.getId(),
                admin.getUsername(),
                admin.getRole(),
                null  // 超级管理员没有restaurantId
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", token);
        result.put("username", admin.getUsername());
        result.put("nickname", admin.getNickname());
        result.put("role", admin.getRole());
        return Result.ok(result);
    }

    // ========== 餐厅管理 ==========
    @GetMapping("/restaurants")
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
    public Result<?> deleteRestaurant(@PathVariable Long id) {
        // 检查是否有关联的管理员
        Long adminCount = adminUserMapper.selectCount(
                new LambdaQueryWrapper<AdminUser>().eq(AdminUser::getRestaurantId, id));
        if (adminCount > 0) {
            throw new BusinessException("该餐厅下还有管理员，请先删除管理员");
        }
        restaurantMapper.deleteById(id);
        return Result.ok();
    }

    // ========== 餐厅管理员管理 ==========
    @GetMapping("/admins")
    public Result<?> listAdmins(@RequestParam(required = false) Long restaurantId) {
        LambdaQueryWrapper<AdminUser> wrapper = new LambdaQueryWrapper<>();
        if (restaurantId != null) {
            wrapper.eq(AdminUser::getRestaurantId, restaurantId);
        }
        List<AdminUser> admins = adminUserMapper.selectList(wrapper.orderByDesc(AdminUser::getId));

        // 关联餐厅名称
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
    public Result<?> createAdmin(@RequestBody AdminRequest req) {
        // 检查用户名是否已存在
        Long count = adminUserMapper.selectCount(
                new LambdaQueryWrapper<AdminUser>().eq(AdminUser::getUsername, req.getUsername()));
        if (count > 0) {
            throw new BusinessException("用户名已存在");
        }

        AdminUser admin = new AdminUser();
        admin.setRestaurantId(req.getRestaurantId());
        admin.setUsername(req.getUsername());
        admin.setPassword(req.getPassword()); // 开发阶段明文
        admin.setRole(req.getRole() != null ? req.getRole() : "admin");
        admin.setStatus(req.getStatus() != null ? req.getStatus() : 1);
        adminUserMapper.insert(admin);
        return Result.ok(admin);
    }

    @PutMapping("/admins/{id}")
    public Result<?> updateAdmin(@PathVariable Long id, @RequestBody AdminRequest req) {
        AdminUser admin = adminUserMapper.selectById(id);
        if (admin == null) throw new BusinessException("管理员不存在");
        if (req.getRestaurantId() != null) admin.setRestaurantId(req.getRestaurantId());
        if (req.getRole() != null) admin.setRole(req.getRole());
        if (req.getStatus() != null) admin.setStatus(req.getStatus());
        if (req.getPassword() != null && !req.getPassword().isEmpty()) {
            admin.setPassword(req.getPassword());
        }
        adminUserMapper.updateById(admin);
        return Result.ok(admin);
    }

    @DeleteMapping("/admins/{id}")
    public Result<?> deleteAdmin(@PathVariable Long id) {
        adminUserMapper.deleteById(id);
        return Result.ok();
    }

    // ========== 平台统计 ==========
    @GetMapping("/stats")
    public Result<?> getStats() {
        Map<String, Object> stats = new LinkedHashMap<>();

        // 餐厅数量
        stats.put("totalRestaurants", restaurantMapper.selectCount(null));
        stats.put("activeRestaurants", restaurantMapper.selectCount(
                new LambdaQueryWrapper<Restaurant>().eq(Restaurant::getStatus, 1)));

        // 管理员数量
        stats.put("totalAdmins", adminUserMapper.selectCount(null));

        // TODO: 订单统计需要查询 order 表
        stats.put("totalOrders", 0);
        stats.put("todayOrders", 0);
        stats.put("totalRevenue", 0);

        return Result.ok(stats);
    }
}
