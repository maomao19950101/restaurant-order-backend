package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.CouponTemplate;
import com.restaurant.mapper.CouponTemplateMapper;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端优惠券控制器
 */
@RestController
@RequestMapping("/api/admin/coupon")
@RequiredArgsConstructor
public class CouponController {

    private final CouponTemplateMapper couponTemplateMapper;

    /**
     * 获取优惠券模板列表
     */
    @GetMapping("/templates")
    public Result<?> getTemplates(@RequestParam Long restaurantId) {
        List<CouponTemplate> templates = couponTemplateMapper.selectList(
                new LambdaQueryWrapper<CouponTemplate>()
                        .eq(CouponTemplate::getRestaurantId, restaurantId)
                        .orderByDesc(CouponTemplate::getCreatedAt));
        return Result.ok(templates);
    }

    /**
     * 创建优惠券模板
     */
    @Data
    public static class CreateTemplateRequest {
        @NotEmpty(message = "名称不能为空")
        private String name;

        @NotEmpty(message = "类型不能为空")
        private String type;

        @NotNull(message = "优惠值不能为空")
        private BigDecimal value;

        private BigDecimal minAmount;
        private BigDecimal maxDiscount;
        private Integer totalCount;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
    }

    @PostMapping("/template")
    public Result<?> createTemplate(@RequestParam Long restaurantId,
                                     @RequestBody CreateTemplateRequest req) {
        CouponTemplate template = new CouponTemplate();
        template.setRestaurantId(restaurantId);
        template.setName(req.getName());
        template.setType(req.getType());
        template.setValue(req.getValue());
        template.setMinAmount(req.getMinAmount() != null ? req.getMinAmount() : BigDecimal.ZERO);
        template.setMaxDiscount(req.getMaxDiscount());
        template.setTotalCount(req.getTotalCount() != null ? req.getTotalCount() : -1);
        template.setUsedCount(0);
        template.setStartTime(req.getStartTime());
        template.setEndTime(req.getEndTime());
        template.setStatus(1);
        couponTemplateMapper.insert(template);

        return Result.ok(template);
    }

    /**
     * 更新优惠券模板
     */
    @PutMapping("/template/{id}")
    public Result<?> updateTemplate(@PathVariable Long id,
                                     @RequestBody CreateTemplateRequest req) {
        CouponTemplate template = couponTemplateMapper.selectById(id);
        if (template == null) {
            throw new BusinessException("优惠券模板不存在");
        }

        template.setName(req.getName());
        template.setType(req.getType());
        template.setValue(req.getValue());
        template.setMinAmount(req.getMinAmount());
        template.setMaxDiscount(req.getMaxDiscount());
        template.setTotalCount(req.getTotalCount());
        template.setStartTime(req.getStartTime());
        template.setEndTime(req.getEndTime());
        couponTemplateMapper.updateById(template);

        return Result.ok(template);
    }

    /**
     * 更新优惠券状态
     */
    @PutMapping("/template/{id}/status")
    public Result<?> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        CouponTemplate template = couponTemplateMapper.selectById(id);
        if (template == null) {
            throw new BusinessException("优惠券模板不存在");
        }

        template.setStatus(status);
        couponTemplateMapper.updateById(template);

        return Result.ok("状态更新成功");
    }

    /**
     * 删除优惠券模板
     */
    @DeleteMapping("/template/{id}")
    public Result<?> deleteTemplate(@PathVariable Long id) {
        couponTemplateMapper.deleteById(id);
        return Result.ok("删除成功");
    }
}
