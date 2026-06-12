package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.CouponTemplate;
import com.restaurant.entity.UserCoupon;
import com.restaurant.mapper.CouponTemplateMapper;
import com.restaurant.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 优惠券服务 - 处理优惠券相关业务逻辑
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponService {

    private final CouponTemplateMapper couponTemplateMapper;
    private final UserCouponMapper userCouponMapper;

    /**
     * 获取可领取的优惠券列表
     */
    public List<Map<String, Object>> getAvailableCoupons(Long restaurantId, Long memberId) {
        // 查询启用的优惠券模板
        List<CouponTemplate> templates = couponTemplateMapper.selectList(
                new LambdaQueryWrapper<CouponTemplate>()
                        .eq(CouponTemplate::getRestaurantId, restaurantId)
                        .eq(CouponTemplate::getStatus, 1)
                        .le(CouponTemplate::getStartTime, LocalDateTime.now())
                        .ge(CouponTemplate::getEndTime, LocalDateTime.now()));

        List<Map<String, Object>> result = new ArrayList<>();
        for (CouponTemplate template : templates) {
            // 检查是否还有库存
            if (template.getTotalCount() != -1 && template.getUsedCount() >= template.getTotalCount()) {
                continue;
            }

            // 检查用户是否已领取
            Long receivedCount = userCouponMapper.selectCount(
                    new LambdaQueryWrapper<UserCoupon>()
                            .eq(UserCoupon::getMemberId, memberId)
                            .eq(UserCoupon::getTemplateId, template.getId()));

            Map<String, Object> coupon = new LinkedHashMap<>();
            coupon.put("id", template.getId());
            coupon.put("name", template.getName());
            coupon.put("type", template.getType());
            coupon.put("value", template.getValue());
            coupon.put("minAmount", template.getMinAmount());
            coupon.put("maxDiscount", template.getMaxDiscount());
            coupon.put("endTime", template.getEndTime());
            coupon.put("canReceive", receivedCount == 0); // 是否可领取
            coupon.put("received", receivedCount > 0); // 是否已领取
            result.add(coupon);
        }

        return result;
    }

    /**
     * 领取优惠券
     */
    @Transactional
    public Map<String, Object> receiveCoupon(Long templateId, Long memberId, Long restaurantId) {
        // 查询优惠券模板
        CouponTemplate template = couponTemplateMapper.selectById(templateId);
        if (template == null) {
            throw new BusinessException("优惠券不存在");
        }

        if (template.getStatus() != 1) {
            throw new BusinessException("优惠券已禁用");
        }

        // 检查是否过期
        LocalDateTime now = LocalDateTime.now();
        if (template.getStartTime() != null && now.isBefore(template.getStartTime())) {
            throw new BusinessException("优惠券未开始");
        }
        if (template.getEndTime() != null && now.isAfter(template.getEndTime())) {
            throw new BusinessException("优惠券已过期");
        }

        // 检查库存
        if (template.getTotalCount() != -1 && template.getUsedCount() >= template.getTotalCount()) {
            throw new BusinessException("优惠券已领完");
        }

        // 检查是否已领取
        Long receivedCount = userCouponMapper.selectCount(
                new LambdaQueryWrapper<UserCoupon>()
                        .eq(UserCoupon::getMemberId, memberId)
                        .eq(UserCoupon::getTemplateId, templateId));
        if (receivedCount > 0) {
            throw new BusinessException("您已领取过该优惠券");
        }

        // 创建用户优惠券
        UserCoupon userCoupon = new UserCoupon();
        userCoupon.setMemberId(memberId);
        userCoupon.setTemplateId(templateId);
        userCoupon.setRestaurantId(restaurantId);
        userCoupon.setStatus(0); // 未使用
        userCoupon.setReceivedAt(now);
        userCoupon.setExpireAt(template.getEndTime());
        userCouponMapper.insert(userCoupon);

        // 更新已领取数量
        template.setUsedCount(template.getUsedCount() + 1);
        couponTemplateMapper.updateById(template);

        log.info("会员 {} 领取优惠券 {}", memberId, templateId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("couponId", userCoupon.getId());
        result.put("name", template.getName());
        result.put("type", template.getType());
        result.put("value", template.getValue());
        result.put("expireAt", userCoupon.getExpireAt());
        return result;
    }

    /**
     * 获取用户优惠券列表
     */
    public List<Map<String, Object>> getUserCoupons(Long memberId, Integer status) {
        LambdaQueryWrapper<UserCoupon> wrapper = new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getMemberId, memberId);

        if (status != null) {
            wrapper.eq(UserCoupon::getStatus, status);
        }

        wrapper.orderByDesc(UserCoupon::getReceivedAt);

        List<UserCoupon> coupons = userCouponMapper.selectList(wrapper);

        // 批量查询优惠券模板信息
        Set<Long> templateIds = new HashSet<>();
        for (UserCoupon coupon : coupons) {
            templateIds.add(coupon.getTemplateId());
        }

        Map<Long, CouponTemplate> templateMap = new HashMap<>();
        if (!templateIds.isEmpty()) {
            List<CouponTemplate> templates = couponTemplateMapper.selectBatchIds(templateIds);
            for (CouponTemplate template : templates) {
                templateMap.put(template.getId(), template);
            }
        }

        // 组装结果
        List<Map<String, Object>> result = new ArrayList<>();
        for (UserCoupon coupon : coupons) {
            CouponTemplate template = templateMap.get(coupon.getTemplateId());
            if (template == null) continue;

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", coupon.getId());
            item.put("templateId", coupon.getTemplateId());
            item.put("name", template.getName());
            item.put("type", template.getType());
            item.put("value", template.getValue());
            item.put("minAmount", template.getMinAmount());
            item.put("maxDiscount", template.getMaxDiscount());
            item.put("status", coupon.getStatus());
            item.put("statusText", getStatusText(coupon.getStatus()));
            item.put("receivedAt", coupon.getReceivedAt());
            item.put("usedAt", coupon.getUsedAt());
            item.put("expireAt", coupon.getExpireAt());
            item.put("expired", coupon.getExpireAt() != null && LocalDateTime.now().isAfter(coupon.getExpireAt()));
            result.add(item);
        }

        return result;
    }

    /**
     * 使用优惠券
     */
    @Transactional
    public BigDecimal useCoupon(Long couponId, String orderNo, BigDecimal orderAmount) {
        // 查询用户优惠券
        UserCoupon userCoupon = userCouponMapper.selectById(couponId);
        if (userCoupon == null) {
            throw new BusinessException("优惠券不存在");
        }

        if (userCoupon.getStatus() != 0) {
            throw new BusinessException("优惠券已使用或已过期");
        }

        // 检查是否过期
        if (userCoupon.getExpireAt() != null && LocalDateTime.now().isAfter(userCoupon.getExpireAt())) {
            userCoupon.setStatus(2); // 已过期
            userCouponMapper.updateById(userCoupon);
            throw new BusinessException("优惠券已过期");
        }

        // 查询优惠券模板
        CouponTemplate template = couponTemplateMapper.selectById(userCoupon.getTemplateId());
        if (template == null) {
            throw new BusinessException("优惠券模板不存在");
        }

        // 检查最低消费
        if (template.getMinAmount() != null && orderAmount.compareTo(template.getMinAmount()) < 0) {
            throw new BusinessException("未达到最低消费金额");
        }

        // 计算优惠金额
        BigDecimal discount = calculateDiscount(template, orderAmount);

        // 更新优惠券状态
        userCoupon.setStatus(1); // 已使用
        userCoupon.setOrderNo(orderNo);
        userCoupon.setUsedAt(LocalDateTime.now());
        userCouponMapper.updateById(userCoupon);

        log.info("优惠券 {} 已使用，优惠金额: {}", couponId, discount);

        return discount;
    }

    /**
     * 退还优惠券
     */
    @Transactional
    public void refundCoupon(String orderNo) {
        UserCoupon userCoupon = userCouponMapper.selectOne(
                new LambdaQueryWrapper<UserCoupon>()
                        .eq(UserCoupon::getOrderNo, orderNo)
                        .eq(UserCoupon::getStatus, 1));

        if (userCoupon != null) {
            userCoupon.setStatus(0); // 恢复为未使用
            userCoupon.setOrderNo(null);
            userCoupon.setUsedAt(null);
            userCouponMapper.updateById(userCoupon);

            log.info("优惠券 {} 已退还", userCoupon.getId());
        }
    }

    /**
     * 获取用户可用优惠券数量
     */
    public int getAvailableCouponCount(Long memberId) {
        return (int) userCouponMapper.selectCount(
                new LambdaQueryWrapper<UserCoupon>()
                        .eq(UserCoupon::getMemberId, memberId)
                        .eq(UserCoupon::getStatus, 0)
                        .le(UserCoupon::getExpireAt, LocalDateTime.now()));
    }

    /**
     * 计算优惠金额
     */
    private BigDecimal calculateDiscount(CouponTemplate template, BigDecimal orderAmount) {
        BigDecimal discount;

        switch (template.getType()) {
            case "fixed":
                // 满减券：直接减固定金额
                discount = template.getValue();
                break;

            case "discount":
                // 折扣券：按折扣率计算
                discount = orderAmount.multiply(BigDecimal.ONE.subtract(template.getValue()));
                // 限制最大优惠金额
                if (template.getMaxDiscount() != null && discount.compareTo(template.getMaxDiscount()) > 0) {
                    discount = template.getMaxDiscount();
                }
                break;

            case "free":
                // 免单券：全额减免
                discount = orderAmount;
                break;

            default:
                discount = BigDecimal.ZERO;
        }

        // 确保优惠金额不超过订单金额
        if (discount.compareTo(orderAmount) > 0) {
            discount = orderAmount;
        }

        return discount.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 获取状态文本
     */
    private String getStatusText(int status) {
        switch (status) {
            case 0: return "未使用";
            case 1: return "已使用";
            case 2: return "已过期";
            default: return "未知";
        }
    }
}
