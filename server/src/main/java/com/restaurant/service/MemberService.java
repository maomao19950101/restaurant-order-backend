package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.Member;
import com.restaurant.entity.MemberLevel;
import com.restaurant.entity.PointsRecord;
import com.restaurant.mapper.MemberLevelMapper;
import com.restaurant.mapper.MemberMapper;
import com.restaurant.mapper.PointsRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 会员服务 - 处理会员相关业务逻辑
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberMapper memberMapper;
    private final MemberLevelMapper memberLevelMapper;
    private final PointsRecordMapper pointsRecordMapper;

    /**
     * 获取或创建会员
     */
    @Transactional
    public Member getOrCreateMember(Long restaurantId, String openid, String nickname, String avatar) {
        Member member = memberMapper.selectOne(
                new LambdaQueryWrapper<Member>()
                        .eq(Member::getRestaurantId, restaurantId)
                        .eq(Member::getOpenid, openid));

        if (member == null) {
            // 创建新会员
            member = new Member();
            member.setRestaurantId(restaurantId);
            member.setOpenid(openid);
            member.setNickname(nickname);
            member.setAvatar(avatar);
            member.setLevelId(1L); // 默认等级
            member.setPoints(0);
            member.setTotalPoints(0);
            member.setTotalSpent(BigDecimal.ZERO);
            member.setOrderCount(0);
            member.setStatus(1);
            memberMapper.insert(member);

            log.info("新会员注册: restaurantId={}, openid={}", restaurantId, openid);
        }

        // 查询等级信息
        MemberLevel level = memberLevelMapper.selectById(member.getLevelId());
        if (level != null) {
            member.setLevelName(level.getName());
            member.setLevelDiscount(level.getDiscount());
        }

        return member;
    }

    /**
     * 获取会员信息
     */
    public Member getMember(Long restaurantId, String openid) {
        Member member = memberMapper.selectOne(
                new LambdaQueryWrapper<Member>()
                        .eq(Member::getRestaurantId, restaurantId)
                        .eq(Member::getOpenid, openid));

        if (member == null) {
            return null;
        }

        // 查询等级信息
        MemberLevel level = memberLevelMapper.selectById(member.getLevelId());
        if (level != null) {
            member.setLevelName(level.getName());
            member.setLevelDiscount(level.getDiscount());
        }

        return member;
    }

    /**
     * 更新会员信息
     */
    public void updateMember(Long id, String nickname, String phone) {
        Member member = memberMapper.selectById(id);
        if (member == null) {
            throw new BusinessException("会员不存在");
        }

        if (nickname != null) {
            member.setNickname(nickname);
        }
        if (phone != null) {
            member.setPhone(phone);
        }
        memberMapper.updateById(member);
    }

    /**
     * 添加积分（订单完成后调用）
     */
    @Transactional
    public void addPoints(Long memberId, String orderNo, BigDecimal orderAmount) {
        Member member = memberMapper.selectById(memberId);
        if (member == null) {
            return;
        }

        // 计算积分（1元=1积分）
        int points = orderAmount.intValue();

        // 更新会员积分
        member.setPoints(member.getPoints() + points);
        member.setTotalPoints(member.getTotalPoints() + points);
        member.setTotalSpent(member.getTotalSpent().add(orderAmount));
        member.setOrderCount(member.getOrderCount() + 1);

        // 检查是否需要升级
        checkLevelUp(member);

        memberMapper.updateById(member);

        // 记录积分变动
        PointsRecord record = new PointsRecord();
        record.setMemberId(memberId);
        record.setRestaurantId(member.getRestaurantId());
        record.setOrderNo(orderNo);
        record.setPoints(points);
        record.setType("order");
        record.setDescription("订单消费获得积分");
        pointsRecordMapper.insert(record);

        log.info("会员 {} 获得 {} 积分", memberId, points);
    }

    /**
     * 扣减积分
     */
    @Transactional
    public void deductPoints(Long memberId, String orderNo, int points, String description) {
        Member member = memberMapper.selectById(memberId);
        if (member == null) {
            throw new BusinessException("会员不存在");
        }

        if (member.getPoints() < points) {
            throw new BusinessException("积分不足");
        }

        // 扣减积分
        member.setPoints(member.getPoints() - points);
        memberMapper.updateById(member);

        // 记录积分变动
        PointsRecord record = new PointsRecord();
        record.setMemberId(memberId);
        record.setRestaurantId(member.getRestaurantId());
        record.setOrderNo(orderNo);
        record.setPoints(-points);
        record.setType("exchange");
        record.setDescription(description);
        pointsRecordMapper.insert(record);

        log.info("会员 {} 扣减 {} 积分", memberId, points);
    }

    /**
     * 获取积分记录
     */
    public List<PointsRecord> getPointsRecords(Long memberId, int page, int size) {
        return pointsRecordMapper.selectList(
                new LambdaQueryWrapper<PointsRecord>()
                        .eq(PointsRecord::getMemberId, memberId)
                        .orderByDesc(PointsRecord::getCreatedAt)
                        .last("LIMIT " + size + " OFFSET " + (page - 1) * size));
    }

    /**
     * 获取会员等级列表
     */
    public List<MemberLevel> getLevels(Long restaurantId) {
        return memberLevelMapper.selectList(
                new LambdaQueryWrapper<MemberLevel>()
                        .eq(MemberLevel::getRestaurantId, restaurantId)
                        .orderByAsc(MemberLevel::getSortOrder));
    }

    /**
     * 获取会员统计数据
     */
    public Map<String, Object> getMemberStats(Long restaurantId) {
        // 总会员数
        Long totalMembers = memberMapper.selectCount(
                new LambdaQueryWrapper<Member>()
                        .eq(Member::getRestaurantId, restaurantId));

        // 今日新增
        LocalDateTime todayStart = LocalDateTime.now().toLocalDate().atStartOfDay();
        Long todayNew = memberMapper.selectCount(
                new LambdaQueryWrapper<Member>()
                        .eq(Member::getRestaurantId, restaurantId)
                        .ge(Member::getCreatedAt, todayStart));

        // 活跃会员（30天内有订单）
        // TODO: 需要关联订单表统计

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalMembers", totalMembers);
        stats.put("todayNew", todayNew);
        return stats;
    }

    /**
     * 检查并升级会员等级
     */
    private void checkLevelUp(Member member) {
        // 查询所有等级
        List<MemberLevel> levels = memberLevelMapper.selectList(
                new LambdaQueryWrapper<MemberLevel>()
                        .eq(MemberLevel::getRestaurantId, member.getRestaurantId())
                        .orderByDesc(MemberLevel::getMinPoints));

        for (MemberLevel level : levels) {
            if (member.getTotalPoints() >= level.getMinPoints()) {
                if (!level.getId().equals(member.getLevelId())) {
                    member.setLevelId(level.getId());
                    log.info("会员 {} 升级到 {}", member.getId(), level.getName());
                }
                break;
            }
        }
    }

    /**
     * 获取会员折扣
     */
    public BigDecimal getMemberDiscount(Long restaurantId, String openid) {
        Member member = getMember(restaurantId, openid);
        if (member == null || member.getLevelDiscount() == null) {
            return BigDecimal.ONE;
        }
        return member.getLevelDiscount();
    }
}
