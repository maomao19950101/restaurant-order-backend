package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.Result;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/report")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPER_ADMIN')")
public class AdminReportController {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final DishMapper dishMapper;
    private final DiningTableMapper tableMapper;
    private final WechatUserMapper wechatUserMapper;

    @GetMapping("/overview")
    public Result<?> overview(@RequestParam Long restaurantId, @RequestParam(defaultValue = "today") String period) {
        LocalDateTime[] range = getDateRange(period);
        List<Order> orders = getOrdersInRange(restaurantId, range[0], range[1]);

        BigDecimal revenue = orders.stream().map(Order::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        long totalOrders = orders.size();
        long completedOrders = orders.stream().filter(o -> o.getStatus() == 4).count();
        BigDecimal avgOrderValue = totalOrders > 0 ? revenue.divide(BigDecimal.valueOf(totalOrders), 2, BigDecimal.ROUND_HALF_UP) : BigDecimal.ZERO;

        return Result.ok(Map.of(
                "totalRevenue", revenue,
                "totalOrders", totalOrders,
                "completedOrders", completedOrders,
                "avgOrderValue", avgOrderValue));
    }

    @GetMapping("/trend")
    public Result<?> trend(@RequestParam Long restaurantId, @RequestParam(defaultValue = "7") int days) {
        List<Map<String, Object>> trend = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            LocalDateTime start = date.atStartOfDay();
            LocalDateTime end = date.atTime(LocalTime.MAX);
            List<Order> orders = getOrdersInRange(restaurantId, start, end);
            BigDecimal revenue = orders.stream().map(Order::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            trend.add(Map.of("date", date.toString(), "revenue", revenue, "orderCount", orders.size()));
        }
        return Result.ok(trend);
    }

    @GetMapping("/dish-rank")
    public Result<?> dishRank(@RequestParam Long restaurantId,
                              @RequestParam(defaultValue = "today") String period,
                              @RequestParam(defaultValue = "10") int limit) {
        LocalDateTime[] range = getDateRange(period);
        List<Order> orders = getOrdersInRange(restaurantId, range[0], range[1]);
        List<Long> orderIds = orders.stream().map(Order::getId).collect(Collectors.toList());
        if (orderIds.isEmpty()) return Result.ok(List.of());

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().in(OrderItem::getOrderId, orderIds));

        Map<String, int[]> rank = new LinkedHashMap<>();
        for (OrderItem item : items) {
            rank.computeIfAbsent(item.getDishName(), k -> new int[]{0, 0});
            rank.get(item.getDishName())[0] += item.getQuantity();
            rank.get(item.getDishName())[1] += item.getSubtotal().intValue();
        }

        List<Map<String, Object>> result = rank.entrySet().stream()
                .sorted((a, b) -> b.getValue()[0] - a.getValue()[0])
                .limit(limit)
                .map(e -> Map.<String, Object>of("dishName", e.getKey(), "quantity", e.getValue()[0], "revenue", e.getValue()[1]))
                .collect(Collectors.toList());

        return Result.ok(result);
    }

    @GetMapping("/time-analysis")
    public Result<?> timeAnalysis(@RequestParam Long restaurantId, @RequestParam(required = false) String date) {
        LocalDate d = date != null ? LocalDate.parse(date) : LocalDate.now();
        List<Order> orders = getOrdersInRange(restaurantId, d.atStartOfDay(), d.atTime(LocalTime.MAX));

        Map<Integer, Long> hourMap = orders.stream()
                .collect(Collectors.groupingBy(o -> o.getCreatedAt().getHour(), Collectors.counting()));

        List<Map<String, Object>> result = new ArrayList<>();
        for (int h = 0; h < 24; h++) {
            result.add(Map.of("hour", h, "orderCount", hourMap.getOrDefault(h, 0L)));
        }
        return Result.ok(result);
    }

    @GetMapping("/order-status")
    public Result<?> orderStatus(@RequestParam Long restaurantId, @RequestParam(defaultValue = "today") String period) {
        LocalDateTime[] range = getDateRange(period);
        List<Order> orders = getOrdersInRange(restaurantId, range[0], range[1]);

        Map<String, Long> statusMap = orders.stream()
                .collect(Collectors.groupingBy(o -> getStatusText(o.getStatus()), Collectors.counting()));

        return Result.ok(statusMap);
    }

    @GetMapping("/table-usage")
    public Result<?> tableUsage(@RequestParam Long restaurantId, @RequestParam(defaultValue = "today") String period) {
        List<DiningTable> tables = tableMapper.selectList(
                new LambdaQueryWrapper<DiningTable>().eq(DiningTable::getRestaurantId, restaurantId));
        long total = tables.size();
        long inUse = tables.stream().filter(t -> t.getStatus() == 1).count();
        long dirty = tables.stream().filter(t -> t.getStatus() == 2).count();
        long free = tables.stream().filter(t -> t.getStatus() == 0).count();

        return Result.ok(Map.of("total", total, "inUse", inUse, "dirty", dirty, "free", free));
    }

    @GetMapping("/member-stats")
    public Result<?> memberStats(@RequestParam Long restaurantId) {
        long totalMembers = wechatUserMapper.selectCount(null);
        return Result.ok(Map.of("totalMembers", totalMembers));
    }

    @GetMapping("/dish-profit")
    public Result<?> dishProfit(@RequestParam Long restaurantId,
                                @RequestParam(defaultValue = "today") String period,
                                @RequestParam(defaultValue = "10") int limit) {
        LocalDateTime[] range = getDateRange(period);
        List<Order> orders = getOrdersInRange(restaurantId, range[0], range[1]);
        List<Long> orderIds = orders.stream().map(Order::getId).collect(Collectors.toList());
        if (orderIds.isEmpty()) return Result.ok(List.of());

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().in(OrderItem::getOrderId, orderIds));

        Map<String, BigDecimal[]> profit = new LinkedHashMap<>();
        for (OrderItem item : items) {
            profit.computeIfAbsent(item.getDishName(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            profit.get(item.getDishName())[0] = profit.get(item.getDishName())[0].add(item.getSubtotal());
        }

        return Result.ok(profit.entrySet().stream()
                .sorted((a, b) -> b.getValue()[0].compareTo(a.getValue()[0]))
                .limit(limit)
                .map(e -> Map.of("dishName", e.getKey(), "revenue", e.getValue()[0]))
                .collect(Collectors.toList()));
    }

    @GetMapping("/member-consumption")
    public Result<?> memberConsumption(@RequestParam Long restaurantId, @RequestParam(defaultValue = "today") String period) {
        return Result.ok(Map.of("data", List.of()));
    }

    @GetMapping("/repeat-customer")
    public Result<?> repeatCustomer(@RequestParam Long restaurantId, @RequestParam(defaultValue = "30") int days) {
        LocalDateTime start = LocalDateTime.now().minusDays(days);
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, start));

        Map<String, Long> customerOrders = orders.stream()
                .collect(Collectors.groupingBy(Order::getOpenid, Collectors.counting()));

        long repeatCustomers = customerOrders.values().stream().filter(count -> count > 1).count();
        long totalCustomers = customerOrders.size();

        return Result.ok(Map.of("totalCustomers", totalCustomers, "repeatCustomers", repeatCustomers));
    }

    @GetMapping("/heatmap")
    public Result<?> heatmap(@RequestParam Long restaurantId, @RequestParam(defaultValue = "7") int days) {
        LocalDateTime start = LocalDateTime.now().minusDays(days);
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, start));

        Map<String, Long> heatmap = new LinkedHashMap<>();
        for (Order o : orders) {
            String key = o.getCreatedAt().getDayOfWeek().getValue() + "-" + o.getCreatedAt().getHour();
            heatmap.merge(key, 1L, Long::sum);
        }
        return Result.ok(heatmap);
    }

    @GetMapping("/comparison")
    public Result<?> comparison(@RequestParam Long restaurantId, @RequestParam(defaultValue = "today") String period) {
        LocalDateTime[] current = getDateRange(period);
        long daysDiff = java.time.Duration.between(current[0], current[1]).toDays();
        LocalDateTime[] previous = new LocalDateTime[]{current[0].minusDays(daysDiff), current[0]};

        List<Order> currentOrders = getOrdersInRange(restaurantId, current[0], current[1]);
        List<Order> previousOrders = getOrdersInRange(restaurantId, previous[0], previous[1]);

        BigDecimal currentRevenue = currentOrders.stream().map(Order::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal previousRevenue = previousOrders.stream().map(Order::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        return Result.ok(Map.of(
                "currentRevenue", currentRevenue,
                "previousRevenue", previousRevenue,
                "currentOrders", currentOrders.size(),
                "previousOrders", previousOrders.size()));
    }

    private List<Order> getOrdersInRange(Long restaurantId, LocalDateTime start, LocalDateTime end) {
        return orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ne(Order::getStatus, 5)
                        .ge(Order::getCreatedAt, start)
                        .le(Order::getCreatedAt, end));
    }

    private LocalDateTime[] getDateRange(String period) {
        LocalDate today = LocalDate.now();
        return switch (period) {
            case "week" -> new LocalDateTime[]{today.minusDays(7).atStartOfDay(), today.atTime(LocalTime.MAX)};
            case "month" -> new LocalDateTime[]{today.minusDays(30).atStartOfDay(), today.atTime(LocalTime.MAX)};
            case "quarter" -> new LocalDateTime[]{today.minusDays(90).atStartOfDay(), today.atTime(LocalTime.MAX)};
            case "year" -> new LocalDateTime[]{today.minusDays(365).atStartOfDay(), today.atTime(LocalTime.MAX)};
            default -> new LocalDateTime[]{today.atStartOfDay(), today.atTime(LocalTime.MAX)};
        };
    }

    private String getStatusText(int status) {
        return switch (status) {
            case -1 -> "待支付";
            case 0 -> "待接单";
            case 1 -> "已接单";
            case 2 -> "制作中";
            case 3 -> "已出餐";
            case 4 -> "已完成";
            case 5 -> "已取消";
            default -> "未知";
        };
    }
}
