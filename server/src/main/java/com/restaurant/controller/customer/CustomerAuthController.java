package com.restaurant.controller.customer;

import com.restaurant.common.Result;
import com.restaurant.wechat.WechatLoginService;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/customer/auth")
@RequiredArgsConstructor
public class CustomerAuthController {

    private final WechatLoginService wechatLoginService;

    @Data
    public static class WxLoginRequest {
        @NotBlank(message = "code不能为空")
        private String code;
    }

    @PostMapping("/wx-login")
    public Result<?> wxLogin(@RequestBody WxLoginRequest req) {
        Map<String, Object> result = wechatLoginService.login(req.getCode());
        return Result.ok(result);
    }
}
