package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.entity.Member;
import com.restaurant.entity.MemberLevel;
import com.restaurant.service.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 管理端会员控制器
 */
@RestController
@RequestMapping("/api/admin/member")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    /**
     * 获取会员列表
     */
    @GetMapping("/list")
    public Result<?> getMemberList(@RequestParam Long restaurantId,
                                    @RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "10") int size) {
        // TODO: 实现会员列表查询
        return Result.ok("待实现");
    }

    /**
     * 获取会员统计
     */
    @GetMapping("/stats")
    public Result<?> getMemberStats(@RequestParam Long restaurantId) {
        Map<String, Object> stats = memberService.getMemberStats(restaurantId);
        return Result.ok(stats);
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
