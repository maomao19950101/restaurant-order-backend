package com.restaurant.wechat;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.WechatUser;
import com.restaurant.mapper.WechatUserMapper;
import com.restaurant.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class WechatLoginService {

    private final WechatConfig wechatConfig;
    private final WechatUserMapper wechatUserMapper;
    private final JwtUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    private static final String SESSION_KEY_PREFIX = "wechat:session:";

    public Map<String, Object> login(String code) {
        String url = String.format(
                "https://api.weixin.qq.com/sns/jscode2session?appid=%s&secret=%s&js_code=%s&grant_type=authorization_code",
                wechatConfig.getAppid(), wechatConfig.getSecret(), code);

        RestTemplate restTemplate = new RestTemplate();
        String response = restTemplate.getForObject(url, String.class);
        JsonNode json;
        try {
            json = objectMapper.readTree(response);
        } catch (Exception e) {
            throw new BusinessException("微信登录失败: 解析响应异常");
        }

        if (json.has("errcode") && json.get("errcode").asInt() != 0) {
            String errMsg = json.has("errmsg") ? json.get("errmsg").asText() : "未知错误";
            throw new BusinessException("微信登录失败: " + errMsg);
        }

        String openid = json.get("openid").asText();
        String sessionKey = json.get("session_key").asText();
        String unionid = json.has("unionid") ? json.get("unionid").asText() : null;

        String sessionToken = UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set(
                SESSION_KEY_PREFIX + sessionToken, sessionKey, 7, TimeUnit.DAYS);

        WechatUser user = wechatUserMapper.selectOne(
                new LambdaQueryWrapper<WechatUser>().eq(WechatUser::getOpenid, openid));

        if (user == null) {
            user = new WechatUser();
            user.setOpenid(openid);
            user.setUnionid(unionid);
            user.setMemberLevel(1);
            user.setPoints(0);
            user.setTotalPoints(0);
            user.setCreatedAt(LocalDateTime.now());
            user.setLastLoginAt(LocalDateTime.now());
            wechatUserMapper.insert(user);
        } else {
            user.setLastLoginAt(LocalDateTime.now());
            if (unionid != null) user.setUnionid(unionid);
            wechatUserMapper.updateById(user);
        }

        String token = jwtUtil.generateToken(user.getId(), openid, "customer", null);

        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("sessionToken", sessionToken);
        result.put("openid", openid);
        result.put("userId", user.getId());
        result.put("nickname", user.getNickname());
        result.put("memberLevel", user.getMemberLevel());
        result.put("points", user.getPoints());
        return result;
    }

    public String getSessionKey(String sessionToken) {
        return redisTemplate.opsForValue().get(SESSION_KEY_PREFIX + sessionToken);
    }
}
