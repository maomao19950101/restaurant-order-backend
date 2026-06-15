package com.restaurant.controller.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.Result;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/customer/member")
@RequiredArgsConstructor
public class CustomerMemberController {

    private final WechatUserMapper wechatUserMapper;
    private final PointsRecordMapper pointsRecordMapper;
    private final MemberLevelMapper memberLevelMapper;

    @GetMapping("/info")
    public Result<?> info(@RequestParam Long restaurantId, @RequestParam String openid) {
        WechatUser user = wechatUserMapper.selectOne(
                new LambdaQueryWrapper<WechatUser>().eq(WechatUser::getOpenid, openid));
        if (user == null) return Result.ok(Map.of("openid", openid, "memberLevel", 1, "points", 0));
        return Result.ok(user);
    }

    @PostMapping("/info")
    public Result<?> getOrCreate(@RequestBody Map<String, Object> req) {
        String openid = (String) req.get("openid");
        WechatUser user = wechatUserMapper.selectOne(
                new LambdaQueryWrapper<WechatUser>().eq(WechatUser::getOpenid, openid));
        if (user == null) {
            user = new WechatUser();
            user.setOpenid(openid);
            user.setMemberLevel(1);
            user.setPoints(0);
            user.setTotalPoints(0);
            wechatUserMapper.insert(user);
        }
        return Result.ok(user);
    }

    @PutMapping("/{id}")
    public Result<?> update(@PathVariable Long id, @RequestBody WechatUser req) {
        WechatUser user = wechatUserMapper.selectById(id);
        if (user == null) return Result.error(404, "用户不存在");
        if (req.getNickname() != null) user.setNickname(req.getNickname());
        if (req.getAvatar() != null) user.setAvatar(req.getAvatar());
        if (req.getPhone() != null) user.setPhone(req.getPhone());
        wechatUserMapper.updateById(user);
        return Result.ok(user);
    }

    @GetMapping("/points/records")
    public Result<?> pointsRecords(@RequestParam String openid,
                                    @RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "20") int size) {
        return Result.ok(pointsRecordMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size),
                new LambdaQueryWrapper<PointsRecord>()
                        .eq(PointsRecord::getOpenid, openid)
                        .orderByDesc(PointsRecord::getCreatedAt)));
    }

    @GetMapping("/levels")
    public Result<?> levels(@RequestParam Long restaurantId) {
        List<MemberLevel> levels = memberLevelMapper.selectList(
                new LambdaQueryWrapper<MemberLevel>()
                        .eq(MemberLevel::getRestaurantId, restaurantId)
                        .orderByAsc(MemberLevel::getLevel));
        return Result.ok(levels);
    }
}
