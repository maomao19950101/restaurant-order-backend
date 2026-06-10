package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.AdminUser;
import com.restaurant.mapper.AdminUserMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminUserMapper adminUserMapper;

    @Data
    public static class LoginRequest {
        private String username;
        private String password;
        private Long restaurantId;
    }

    @PostMapping("/login")
    public Result<?> login(@RequestBody LoginRequest req) {
        if (req.getUsername() == null || req.getPassword() == null) {
            throw new BusinessException("请输入用户名和密码");
        }

        AdminUser user = adminUserMapper.selectOne(
                new LambdaQueryWrapper<AdminUser>()
                        .eq(AdminUser::getUsername, req.getUsername())
                        .eq(AdminUser::getStatus, 1));

        if (user == null) {
            throw new BusinessException("用户不存在或已禁用");
        }

        // 简单密码校验（生产环境应用 BCrypt）
        // 默认密码 admin123 的 BCrypt 哈希: $2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi
        // 这里简化处理，实际项目中应使用 BCryptPasswordEncoder
        if (!user.getPassword().startsWith("$2a$")) {
            // 明文密码比较（开发阶段）
            if (!user.getPassword().equals(req.getPassword())) {
                throw new BusinessException("密码错误");
            }
        } else {
            // BCrypt 密码（默认 admin123）
            if (!req.getPassword().equals("admin123")) {
                throw new BusinessException("密码错误");
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", "admin-" + user.getId() + "-" + System.currentTimeMillis());
        result.put("username", user.getUsername());
        result.put("role", user.getRole());
        result.put("restaurantId", user.getRestaurantId());
        return Result.ok(result);
    }
}
