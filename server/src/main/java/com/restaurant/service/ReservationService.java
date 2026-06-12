package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Constants;
import com.restaurant.entity.DiningTable;
import com.restaurant.entity.Reservation;
import com.restaurant.mapper.DiningTableMapper;
import com.restaurant.mapper.ReservationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 桌台预约服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationMapper reservationMapper;
    private final DiningTableMapper tableMapper;

    /**
     * 预约状态常量
     */
    public static final int STATUS_PENDING = 0;    // 待确认
    public static final int STATUS_CONFIRMED = 1;  // 已确认
    public static final int STATUS_CANCELLED = 2;  // 已取消
    public static final int STATUS_COMPLETED = 3;  // 已完成
    public static final int STATUS_EXPIRED = 4;    // 已过期

    public static final Map<Integer, String> STATUS_MAP = Map.of(
            STATUS_PENDING, "待确认",
            STATUS_CONFIRMED, "已确认",
            STATUS_CANCELLED, "已取消",
            STATUS_COMPLETED, "已完成",
            STATUS_EXPIRED, "已过期"
    );

    /**
     * 创建预约
     */
    @Transactional
    public Reservation createReservation(Long restaurantId, String customerName, String customerPhone,
                                          Integer partySize, LocalDateTime reservationTime,
                                          Long tableId, String openid, String remark) {
        // 验证预约时间（不能是过去的时间）
        if (reservationTime.isBefore(LocalDateTime.now())) {
            throw new BusinessException("预约时间不能是过去的时间");
        }

        // 验证预约时间（不能超过30天）
        if (reservationTime.isAfter(LocalDateTime.now().plusDays(30))) {
            throw new BusinessException("预约时间不能超过30天");
        }

        // 验证用餐人数
        if (partySize < 1 || partySize > 50) {
            throw new BusinessException("用餐人数必须在1-50人之间");
        }

        // 如果指定了桌台，验证桌台是否存在和可用
        if (tableId != null) {
            DiningTable table = tableMapper.selectById(tableId);
            if (table == null || !table.getRestaurantId().equals(restaurantId)) {
                throw new BusinessException("桌台不存在");
            }
            if (table.getSeats() < partySize) {
                throw new BusinessException("桌台座位不足，该桌台最多容纳" + table.getSeats() + "人");
            }

            // 检查该时段是否有其他预约
            Long conflictCount = reservationMapper.selectCount(
                    new LambdaQueryWrapper<Reservation>()
                            .eq(Reservation::getTableId, tableId)
                            .eq(Reservation::getStatus, STATUS_CONFIRMED)
                            .between(Reservation::getReservationTime,
                                    reservationTime.minusHours(2),
                                    reservationTime.plusHours(2)));
            if (conflictCount > 0) {
                throw new BusinessException("该桌台在该时段已有预约");
            }
        }

        // 创建预约
        Reservation reservation = new Reservation();
        reservation.setRestaurantId(restaurantId);
        reservation.setTableId(tableId);
        reservation.setCustomerName(customerName);
        reservation.setCustomerPhone(customerPhone);
        reservation.setPartySize(partySize);
        reservation.setReservationTime(reservationTime);
        reservation.setStatus(STATUS_PENDING);
        reservation.setOpenid(openid);
        reservation.setRemark(remark);
        reservationMapper.insert(reservation);

        log.info("创建预约: 餐厅{}, 顾客{}, 时间{}", restaurantId, customerName, reservationTime);
        return reservation;
    }

    /**
     * 获取预约详情
     */
    public Reservation getReservation(Long id) {
        Reservation reservation = reservationMapper.selectById(id);
        if (reservation == null) {
            throw new BusinessException("预约不存在");
        }
        return reservation;
    }

    /**
     * 获取餐厅预约列表
     */
    public List<Reservation> getRestaurantReservations(Long restaurantId, Integer status,
                                                        LocalDateTime startDate, LocalDateTime endDate) {
        LambdaQueryWrapper<Reservation> wrapper = new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getRestaurantId, restaurantId);

        if (status != null) {
            wrapper.eq(Reservation::getStatus, status);
        }
        if (startDate != null) {
            wrapper.ge(Reservation::getReservationTime, startDate);
        }
        if (endDate != null) {
            wrapper.le(Reservation::getReservationTime, endDate);
        }

        wrapper.orderByAsc(Reservation::getReservationTime);
        return reservationMapper.selectList(wrapper);
    }

    /**
     * 获取用户预约列表
     */
    public List<Reservation> getUserReservations(String openid) {
        return reservationMapper.selectList(
                new LambdaQueryWrapper<Reservation>()
                        .eq(Reservation::getOpenid, openid)
                        .orderByDesc(Reservation::getReservationTime));
    }

    /**
     * 确认预约
     */
    @Transactional
    public Reservation confirmReservation(Long id) {
        Reservation reservation = getReservation(id);
        if (reservation.getStatus() != STATUS_PENDING) {
            throw new BusinessException("只能确认待确认状态的预约");
        }

        reservation.setStatus(STATUS_CONFIRMED);
        reservation.setConfirmedAt(LocalDateTime.now());
        reservationMapper.updateById(reservation);

        log.info("确认预约: {}", id);
        return reservation;
    }

    /**
     * 取消预约
     */
    @Transactional
    public Reservation cancelReservation(Long id, String cancelReason) {
        Reservation reservation = getReservation(id);
        if (reservation.getStatus() == STATUS_CANCELLED || reservation.getStatus() == STATUS_COMPLETED) {
            throw new BusinessException("该预约已取消或已完成");
        }

        reservation.setStatus(STATUS_CANCELLED);
        reservation.setCancelledAt(LocalDateTime.now());
        reservation.setCancelReason(cancelReason);
        reservationMapper.updateById(reservation);

        log.info("取消预约: {}, 原因: {}", id, cancelReason);
        return reservation;
    }

    /**
     * 完成预约
     */
    @Transactional
    public Reservation completeReservation(Long id) {
        Reservation reservation = getReservation(id);
        if (reservation.getStatus() != STATUS_CONFIRMED) {
            throw new BusinessException("只能完成已确认状态的预约");
        }

        reservation.setStatus(STATUS_COMPLETED);
        reservationMapper.updateById(reservation);

        log.info("完成预约: {}", id);
        return reservation;
    }

    /**
     * 自动过期处理（定时任务调用）
     */
    @Transactional
    public int expireReservations() {
        List<Reservation> expired = reservationMapper.selectList(
                new LambdaQueryWrapper<Reservation>()
                        .in(Reservation::getStatus, STATUS_PENDING, STATUS_CONFIRMED)
                        .lt(Reservation::getReservationTime, LocalDateTime.now().minusHours(1)));

        for (Reservation reservation : expired) {
            reservation.setStatus(STATUS_EXPIRED);
            reservationMapper.updateById(reservation);
        }

        log.info("自动过期预约数量: {}", expired.size());
        return expired.size();
    }

    /**
     * 获取预约统计
     */
    public Map<String, Object> getReservationStats(Long restaurantId) {
        LocalDateTime todayStart = LocalDateTime.now().toLocalDate().atStartOfDay();
        LocalDateTime todayEnd = todayStart.plusDays(1);

        // 今日预约数
        Long todayCount = reservationMapper.selectCount(
                new LambdaQueryWrapper<Reservation>()
                        .eq(Reservation::getRestaurantId, restaurantId)
                        .ge(Reservation::getReservationTime, todayStart)
                        .lt(Reservation::getReservationTime, todayEnd));

        // 待确认数
        Long pendingCount = reservationMapper.selectCount(
                new LambdaQueryWrapper<Reservation>()
                        .eq(Reservation::getRestaurantId, restaurantId)
                        .eq(Reservation::getStatus, STATUS_PENDING));

        // 已确认数
        Long confirmedCount = reservationMapper.selectCount(
                new LambdaQueryWrapper<Reservation>()
                        .eq(Reservation::getRestaurantId, restaurantId)
                        .eq(Reservation::getStatus, STATUS_CONFIRMED)
                        .ge(Reservation::getReservationTime, todayStart));

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("todayCount", todayCount);
        stats.put("pendingCount", pendingCount);
        stats.put("confirmedCount", confirmedCount);
        return stats;
    }

    /**
     * 自动分配桌台
     */
    public DiningTable autoAssignTable(Long restaurantId, Integer partySize, LocalDateTime reservationTime) {
        // 查询所有可用桌台
        List<DiningTable> tables = tableMapper.selectList(
                new LambdaQueryWrapper<DiningTable>()
                        .eq(DiningTable::getRestaurantId, restaurantId)
                        .ge(DiningTable::getSeats, partySize)
                        .orderByAsc(DiningTable::getSeats));

        for (DiningTable table : tables) {
            // 检查该时段是否有预约
            Long conflictCount = reservationMapper.selectCount(
                    new LambdaQueryWrapper<Reservation>()
                            .eq(Reservation::getTableId, table.getId())
                            .eq(Reservation::getStatus, STATUS_CONFIRMED)
                            .between(Reservation::getReservationTime,
                                    reservationTime.minusHours(2),
                                    reservationTime.plusHours(2)));
            if (conflictCount == 0) {
                return table;
            }
        }

        return null;
    }
}
