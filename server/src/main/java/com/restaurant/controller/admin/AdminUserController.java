package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.AdminUser;
import com.restaurant.mapper.AdminUserMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/user")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminUserController {

    private final AdminUserMapper adminUserMapper;
    private final PasswordEncoder passwordEncoder;

    @GetMapping
    public Result<?> list(@RequestParam(required = false) Long restaurantId) {
        LambdaQueryWrapper<AdminUser> wrapper = new LambdaQueryWrapper<>();
        if (restaurantId != null) wrapper.eq(AdminUser::getRestaurantId, restaurantId);
        return Result.ok(adminUserMapper.selectList(wrapper.orderByDesc(AdminUser::getId)));
    }

    @Data
    public static class UserRequest {
        private Long restaurantId;
        private String username;
        private String password;
        private String role;
        private Integer status;
    }

    @PostMapping
    public Result<?> create(@RequestBody UserRequest req) {
        Long count = adminUserMapper.selectCount(
                new LambdaQueryWrapper<AdminUser>().eq(AdminUser::getUsername, req.getUsername()));
        if (count > 0) throw new BusinessException("用户名已存在");

        AdminUser user = new AdminUser();
        user.setRestaurantId(req.getRestaurantId());
        user.setUsername(req.getUsername());
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setRole(req.getRole() != null ? req.getRole() : "admin");
        user.setStatus(req.getStatus() != null ? req.getStatus() : 1);
        adminUserMapper.insert(user);
        return Result.ok(user);
    }

    @PutMapping("/{id}")
    public Result<?> update(@PathVariable Long id, @RequestBody UserRequest req) {
        AdminUser user = adminUserMapper.selectById(id);
        if (user == null) throw new BusinessException("管理员不存在");
        if (req.getRestaurantId() != null) user.setRestaurantId(req.getRestaurantId());
        if (req.getRole() != null) user.setRole(req.getRole());
        if (req.getStatus() != null) user.setStatus(req.getStatus());
        if (req.getPassword() != null && !req.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode(req.getPassword()));
        }
        adminUserMapper.updateById(user);
        return Result.ok(user);
    }

    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id) {
        adminUserMapper.deleteById(id);
        return Result.ok();
    }
}
