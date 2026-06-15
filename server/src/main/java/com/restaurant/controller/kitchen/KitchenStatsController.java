package com.restaurant.controller.kitchen;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.Result;
import com.restaurant.entity.Dish;
import com.restaurant.entity.Order;
import com.restaurant.entity.OrderItem;
import com.restaurant.mapper.DishMapper;
import com.restaurant.mapper.OrderItemMapper;
import com.restaurant.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/kitchen")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('KITCHEN', 'ADMIN', 'MANAGER', 'SUPER_ADMIN')")
public class KitchenStatsController {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final DishMapper dishMapper;

    /**
     * 获取菜品销售统计
     * period: today, week, month, quarter, halfYear, year
     */
    @GetMapping("/stats/dish-sales")
    public Result<?> getDishSalesStats(
            @RequestParam Long restaurantId,
            @RequestParam(defaultValue = "today") String period) {

        LocalDateTime[] range = getDateRange(period);
        LocalDateTime start = range[0];
        LocalDateTime end = range[1];

        // 查询已完成的订单
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, start)
                        .le(Order::getCreatedAt, end)
                        .in(Order::getStatus, 1, 2, 3, 4) // 已接单、制作中、已出餐、已完成
        );

        if (orders.isEmpty()) {
            return Result.ok(Map.of(
                    "period", period,
                    "startDate", start.toLocalDate().toString(),
                    "endDate", end.toLocalDate().toString(),
                    "totalOrders", 0,
                    "totalAmount", BigDecimal.ZERO,
                    "dishes", List.of()
            ));
        }

        // 查询订单明细
        List<Long> orderIds = orders.stream().map(Order::getId).collect(Collectors.toList());
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .in(OrderItem::getOrderId, orderIds)
        );

        // 按菜品统计销量和金额
        Map<Long, DishStat> dishStatMap = new HashMap<>();
        for (OrderItem item : items) {
            DishStat stat = dishStatMap.computeIfAbsent(item.getDishId(), k -> new DishStat());
            stat.dishId = item.getDishId();
            stat.dishName = item.getDishName();
            stat.quantity += item.getQuantity();
            stat.amount = stat.amount.add(item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }

        // 按销量排序
        List<DishStat> sortedDishes = dishStatMap.values().stream()
                .sorted((a, b) -> b.quantity - a.quantity)
                .collect(Collectors.toList());

        // 计算总金额
        BigDecimal totalAmount = orders.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("period", period);
        result.put("startDate", start.toLocalDate().toString());
        result.put("endDate", end.toLocalDate().toString());
        result.put("totalOrders", orders.size());
        result.put("totalAmount", totalAmount);
        result.put("dishes", sortedDishes);

        return Result.ok(result);
    }

    /**
     * 获取每日销售趋势（最近N天）
     */
    @GetMapping("/stats/daily-trend")
    public Result<?> getDailyTrend(
            @RequestParam Long restaurantId,
            @RequestParam(defaultValue = "7") int days) {

        LocalDateTime start = LocalDate.now().minusDays(days - 1).atStartOfDay();
        LocalDateTime end = LocalDateTime.now();

        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, start)
                        .le(Order::getCreatedAt, end)
                        .in(Order::getStatus, 1, 2, 3, 4)
        );

        // 按日期分组
        Map<LocalDate, DayStat> dayStatMap = new TreeMap<>();
        for (int i = 0; i < days; i++) {
            LocalDate date = LocalDate.now().minusDays(days - 1 - i);
            dayStatMap.put(date, new DayStat(date));
        }

        for (Order order : orders) {
            LocalDate date = order.getCreatedAt().toLocalDate();
            DayStat stat = dayStatMap.get(date);
            if (stat != null) {
                stat.orderCount++;
                stat.amount = stat.amount.add(order.getTotalAmount());
            }
        }

        return Result.ok(dayStatMap.values());
    }

    private LocalDateTime[] getDateRange(String period) {
        LocalDate today = LocalDate.now();
        LocalDateTime start;
        LocalDateTime end = today.plusDays(1).atStartOfDay(); // 今天 23:59:59...

        switch (period) {
            case "today":
                start = today.atStartOfDay();
                break;
            case "week":
                start = today.with(DayOfWeek.MONDAY).atStartOfDay();
                break;
            case "month":
                start = today.withDayOfMonth(1).atStartOfDay();
                break;
            case "quarter":
                int quarterMonth = ((today.getMonthValue() - 1) / 3) * 3 + 1;
                start = LocalDate.of(today.getYear(), quarterMonth, 1).atStartOfDay();
                break;
            case "halfYear":
                int halfYearMonth = today.getMonthValue() <= 6 ? 1 : 7;
                start = LocalDate.of(today.getYear(), halfYearMonth, 1).atStartOfDay();
                break;
            case "year":
                start = LocalDate.of(today.getYear(), 1, 1).atStartOfDay();
                break;
            default:
                start = today.atStartOfDay();
        }

        return new LocalDateTime[]{start, end};
    }

    private static class DishStat {
        Long dishId;
        String dishName;
        int quantity = 0;
        BigDecimal amount = BigDecimal.ZERO;

        public Long getDishId() { return dishId; }
        public String getDishName() { return dishName; }
        public int getQuantity() { return quantity; }
        public BigDecimal getAmount() { return amount; }
    }

    private static class DayStat {
        LocalDate date;
        int orderCount = 0;
        BigDecimal amount = BigDecimal.ZERO;

        DayStat(LocalDate date) { this.date = date; }
        public LocalDate getDate() { return date; }
        public int getOrderCount() { return orderCount; }
        public BigDecimal getAmount() { return amount; }
    }
}
