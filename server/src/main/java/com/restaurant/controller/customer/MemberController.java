package com.restaurant.controller.customer;

import com.restaurant.common.Result;
import com.restaurant.entity.Member;
import com.restaurant.entity.MemberLevel;
import com.restaurant.entity.PointsRecord;
import com.restaurant.service.MemberService;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 顾客端会员控制器
 */
@RestController
@RequestMapping("/api/customer/member")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    /**
     * 获取或创建会员
     */
    @Data
    public static class GetMemberRequest {
        @NotNull(message = "餐厅ID不能为空")
        private Long restaurantId;

        @NotEmpty(message = "用户标识不能为空")
        private String openid;

        private String nickname;
        private String avatar;
    }

    @PostMapping("/info")
    public Result<?> getOrCreateMember(@RequestBody GetMemberRequest req) {
        Member member = memberService.getOrCreateMember(
                req.getRestaurantId(),
                req.getOpenid(),
                req.getNickname(),
                req.getAvatar()
        );
        return Result.ok(member);
    }

    /**
     * 获取会员信息
     */
    @GetMapping("/info")
    public Result<?> getMember(@RequestParam Long restaurantId, @RequestParam String openid) {
        Member member = memberService.getMember(restaurantId, openid);
        return Result.ok(member);
    }

    /**
     * 更新会员信息
     */
    @Data
    public static class UpdateMemberRequest {
        private String nickname;
        private String phone;
    }

    @PutMapping("/{id}")
    public Result<?> updateMember(@PathVariable Long id, @RequestBody UpdateMemberRequest req) {
        memberService.updateMember(id, req.getNickname(), req.getPhone());
        return Result.ok("更新成功");
    }

    /**
     * 获取积分记录
     */
    @GetMapping("/points/records")
    public Result<?> getPointsRecords(@RequestParam Long memberId,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int size) {
        List<PointsRecord> records = memberService.getPointsRecords(memberId, page, size);
        return Result.ok(records);
    }

    /**
     * 获取会员等级列表
     */
    @GetMapping("/levels")
    public Result<?> getLevels(@RequestParam Long restaurantId) {
        List<MemberLevel> levels = memberService.getLevels(restaurantId);
        return Result.ok(levels);
    }
}
