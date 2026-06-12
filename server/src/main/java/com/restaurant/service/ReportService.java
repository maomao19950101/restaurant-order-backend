package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.Constants;
import com.restaurant.entity.Dish;
import com.restaurant.entity.Member;
import com.restaurant.entity.Order;
import com.restaurant.entity.OrderItem;
import com.restaurant.mapper.DishMapper;
import com.restaurant.mapper.MemberMapper;
import com.restaurant.mapper.OrderItemMapper;
import com.restaurant.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 报表服务 - 数据统计分析
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final DishMapper dishMapper;
    private final MemberMapper memberMapper;

    /**
     * 获取营业概览
     */
    public Map<String, Object> getBusinessOverview(Long restaurantId, String period) {
        LocalDateTime startTime = getStartTime(period);
        LocalDateTime endTime = LocalDateTime.now();

        // 查询订单
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, startTime)
                        .le(Order::getCreatedAt, endTime)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        // 计算统计数据
        BigDecimal totalRevenue = orders.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int totalOrders = orders.size();
        int completedOrders = (int) orders.stream()
                .filter(o -> o.getStatus() == Constants.ORDER_COMPLETED)
                .count();

        BigDecimal avgOrderAmount = totalOrders > 0
                ? totalRevenue.divide(BigDecimal.valueOf(totalOrders), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // 计算退款金额（简化处理）
        BigDecimal refundAmount = BigDecimal.ZERO;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalRevenue", totalRevenue);
        result.put("totalOrders", totalOrders);
        result.put("completedOrders", completedOrders);
        result.put("avgOrderAmount", avgOrderAmount);
        result.put("refundAmount", refundAmount);
        result.put("period", period);
        result.put("startTime", startTime);
        result.put("endTime", endTime);

        return result;
    }

    /**
     * 获取销售趋势（按天）
     */
    public List<Map<String, Object>> getSalesTrend(Long restaurantId, int days) {
        LocalDateTime startTime = LocalDateTime.now().minusDays(days);
        LocalDateTime endTime = LocalDateTime.now();

        // 查询订单
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, startTime)
                        .le(Order::getCreatedAt, endTime)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        // 按日期分组
        Map<LocalDate, List<Order>> ordersByDate = orders.stream()
                .collect(Collectors.groupingBy(o -> o.getCreatedAt().toLocalDate()));

        // 生成结果
        List<Map<String, Object>> result = new ArrayList<>();
        LocalDate currentDate = startTime.toLocalDate();
        while (!currentDate.isAfter(endTime.toLocalDate())) {
            List<Order> dayOrders = ordersByDate.getOrDefault(currentDate, Collections.emptyList());

            BigDecimal dayRevenue = dayOrders.stream()
                    .map(Order::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            Map<String, Object> dayData = new LinkedHashMap<>();
            dayData.put("date", currentDate.format(DateTimeFormatter.ofPattern("MM-dd")));
            dayData.put("revenue", dayRevenue);
            dayData.put("orders", dayOrders.size());
            result.add(dayData);

            currentDate = currentDate.plusDays(1);
        }

        return result;
    }

    /**
     * 获取菜品销量排行
     */
    public List<Map<String, Object>> getDishSalesRank(Long restaurantId, String period, int limit) {
        LocalDateTime startTime = getStartTime(period);
        LocalDateTime endTime = LocalDateTime.now();

        // 查询订单
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, startTime)
                        .le(Order::getCreatedAt, endTime)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        if (orders.isEmpty()) {
            return Collections.emptyList();
        }

        // 获取订单ID列表
        List<Long> orderIds = orders.stream()
                .map(Order::getId)
                .collect(Collectors.toList());

        // 查询订单项
        List<OrderItem> orderItems = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .in(OrderItem::getOrderId, orderIds));

        // 按菜品分组统计
        Map<Long, DishSalesStats> dishStats = new HashMap<>();
        for (OrderItem item : orderItems) {
            DishSalesStats stats = dishStats.computeIfAbsent(item.getDishId(), k -> new DishSalesStats());
            stats.dishId = item.getDishId();
            stats.dishName = item.getDishName();
            stats.quantity += item.getQuantity();
            stats.revenue = stats.revenue.add(item.getSubtotal());
        }

        // 排序并返回
        return dishStats.values().stream()
                .sorted((a, b) -> Integer.compare(b.quantity, a.quantity))
                .limit(limit)
                .map(stats -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("dishId", stats.dishId);
                    map.put("dishName", stats.dishName);
                    map.put("quantity", stats.quantity);
                    map.put("revenue", stats.revenue);
                    return map;
                })
                .collect(Collectors.toList());
    }

    /**
     * 获取时段分析
     */
    public Map<String, Object> getTimeAnalysis(Long restaurantId, String dateStr) {
        LocalDate date = dateStr != null ? LocalDate.parse(dateStr) : LocalDate.now();
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime dayEnd = date.atTime(LocalTime.MAX);

        // 查询当日订单
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, dayStart)
                        .le(Order::getCreatedAt, dayEnd)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        // 按小时分组
        Map<Integer, List<Order>> ordersByHour = orders.stream()
                .collect(Collectors.groupingBy(o -> o.getCreatedAt().getHour()));

        // 生成24小时数据
        List<Map<String, Object>> hourData = new ArrayList<>();
        for (int hour = 0; hour < 24; hour++) {
            List<Order> hourOrders = ordersByHour.getOrDefault(hour, Collections.emptyList());

            BigDecimal hourRevenue = hourOrders.stream()
                    .map(Order::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("hour", hour);
            data.put("label", String.format("%02d:00", hour));
            data.put("orders", hourOrders.size());
            data.put("revenue", hourRevenue);
            hourData.add(data);
        }

        // 找出高峰时段
        int peakHour = ordersByHour.entrySet().stream()
                .max(Map.Entry.comparingByValue((a, b) -> Integer.compare(a.size(), b.size())))
                .map(Map.Entry::getKey)
                .orElse(12);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", date);
        result.put("totalOrders", orders.size());
        result.put("peakHour", peakHour);
        result.put("hourData", hourData);

        return result;
    }

    /**
     * 获取订单状态分布
     */
    public Map<String, Object> getOrderStatusDistribution(Long restaurantId, String period) {
        LocalDateTime startTime = getStartTime(period);
        LocalDateTime endTime = LocalDateTime.now();

        // 查询订单
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, startTime)
                        .le(Order::getCreatedAt, endTime));

        // 按状态分组
        Map<Integer, Long> statusCount = orders.stream()
                .collect(Collectors.groupingBy(Order::getStatus, Collectors.counting()));

        // 构建结果
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pending", statusCount.getOrDefault(Constants.ORDER_PENDING, 0L));
        result.put("accepted", statusCount.getOrDefault(Constants.ORDER_ACCEPTED, 0L));
        result.put("cooking", statusCount.getOrDefault(Constants.ORDER_COOKING, 0L));
        result.put("served", statusCount.getOrDefault(Constants.ORDER_SERVED, 0L));
        result.put("completed", statusCount.getOrDefault(Constants.ORDER_COMPLETED, 0L));
        result.put("cancelled", statusCount.getOrDefault(Constants.ORDER_CANCELLED, 0L));

        return result;
    }

    /**
     * 获取桌台使用率
     */
    public Map<String, Object> getTableUsage(Long restaurantId, String period) {
        LocalDateTime startTime = getStartTime(period);
        LocalDateTime endTime = LocalDateTime.now();

        // 查询订单
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, startTime)
                        .le(Order::getCreatedAt, endTime)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        // 按桌台分组
        Map<Long, Long> tableOrders = orders.stream()
                .collect(Collectors.groupingBy(Order::getTableId, Collectors.counting()));

        // 计算平均每桌订单数
        double avgOrdersPerTable = tableOrders.isEmpty() ? 0
                : (double) orders.size() / tableOrders.size();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalOrders", orders.size());
        result.put("usedTables", tableOrders.size());
        result.put("avgOrdersPerTable", Math.round(avgOrdersPerTable * 10) / 10.0);
        result.put("tableDetails", tableOrders);

        return result;
    }

    /**
     * 获取会员统计
     */
    public Map<String, Object> getMemberStats(Long restaurantId) {
        // 查询会员总数
        Long totalMembers = memberMapper.selectCount(
                new LambdaQueryWrapper<Member>()
                        .eq(Member::getRestaurantId, restaurantId));

        // 今日新增
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        Long todayNew = memberMapper.selectCount(
                new LambdaQueryWrapper<Member>()
                        .eq(Member::getRestaurantId, restaurantId)
                        .ge(Member::getCreatedAt, todayStart));

        // 活跃会员（30天内有订单）
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        List<Order> recentOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, thirtyDaysAgo)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        Set<String> activeOpenids = recentOrders.stream()
                .map(Order::getOpenid)
                .collect(Collectors.toSet());

        Long activeMembers = memberMapper.selectCount(
                new LambdaQueryWrapper<Member>()
                        .eq(Member::getRestaurantId, restaurantId)
                        .in(Member::getOpenid, activeOpenids));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalMembers", totalMembers);
        result.put("todayNew", todayNew);
        result.put("activeMembers", activeMembers);
        return result;
    }

    /**
     * 获取菜品毛利分析
     */
    public List<Map<String, Object>> getDishProfitAnalysis(Long restaurantId, String period, int limit) {
        LocalDateTime startTime = getStartTime(period);
        LocalDateTime endTime = LocalDateTime.now();

        // 查询订单
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, startTime)
                        .le(Order::getCreatedAt, endTime)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        if (orders.isEmpty()) {
            return Collections.emptyList();
        }

        // 获取订单ID列表
        List<Long> orderIds = orders.stream()
                .map(Order::getId)
                .collect(Collectors.toList());

        // 查询订单项
        List<OrderItem> orderItems = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .in(OrderItem::getOrderId, orderIds));

        // 查询菜品信息（获取成本价）
        Map<Long, Dish> dishMap = new HashMap<>();
        List<Dish> dishes = dishMapper.selectList(
                new LambdaQueryWrapper<Dish>()
                        .eq(Dish::getRestaurantId, restaurantId));
        for (Dish dish : dishes) {
            dishMap.put(dish.getId(), dish);
        }

        // 按菜品分组统计
        Map<Long, DishProfitStats> statsMap = new HashMap<>();
        for (OrderItem item : orderItems) {
            DishProfitStats stats = statsMap.computeIfAbsent(item.getDishId(), k -> new DishProfitStats());
            stats.dishId = item.getDishId();
            stats.dishName = item.getDishName();
            stats.quantity += item.getQuantity();
            stats.revenue = stats.revenue.add(item.getSubtotal());

            // 计算成本（如果有成本价）
            Dish dish = dishMap.get(item.getDishId());
            if (dish != null && dish.getCostPrice() != null) {
                stats.cost = stats.cost.add(dish.getCostPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            }
        }

        // 排序并返回
        return statsMap.values().stream()
                .sorted((a, b) -> b.revenue.compareTo(a.revenue))
                .limit(limit)
                .map(stats -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("dishId", stats.dishId);
                    map.put("dishName", stats.dishName);
                    map.put("quantity", stats.quantity);
                    map.put("revenue", stats.revenue);
                    map.put("cost", stats.cost);
                    map.put("profit", stats.revenue.subtract(stats.cost));
                    map.put("profitRate", stats.revenue.compareTo(BigDecimal.ZERO) > 0
                            ? stats.revenue.subtract(stats.cost).multiply(BigDecimal.valueOf(100))
                            .divide(stats.revenue, 1, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO);
                    return map;
                })
                .collect(Collectors.toList());
    }

    /**
     * 获取会员消费分析
     */
    public Map<String, Object> getMemberConsumptionAnalysis(Long restaurantId, String period) {
        LocalDateTime startTime = getStartTime(period);
        LocalDateTime endTime = LocalDateTime.now();

        // 查询订单
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, startTime)
                        .le(Order::getCreatedAt, endTime)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        // 分离会员和非会员订单
        // 查询会员列表
        List<Member> members = memberMapper.selectList(
                new LambdaQueryWrapper<Member>()
                        .eq(Member::getRestaurantId, restaurantId));
        Set<String> memberOpenids = members.stream()
                .map(Member::getOpenid)
                .collect(Collectors.toSet());

        List<Order> memberOrders = orders.stream()
                .filter(o -> memberOpenids.contains(o.getOpenid()))
                .collect(Collectors.toList());

        List<Order> nonMemberOrders = orders.stream()
                .filter(o -> !memberOpenids.contains(o.getOpenid()))
                .collect(Collectors.toList());

        // 计算统计数据
        BigDecimal memberRevenue = memberOrders.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal nonMemberRevenue = nonMemberOrders.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal memberAvgOrder = memberOrders.isEmpty() ? BigDecimal.ZERO
                : memberRevenue.divide(BigDecimal.valueOf(memberOrders.size()), 2, RoundingMode.HALF_UP);

        BigDecimal nonMemberAvgOrder = nonMemberOrders.isEmpty() ? BigDecimal.ZERO
                : nonMemberRevenue.divide(BigDecimal.valueOf(nonMemberOrders.size()), 2, RoundingMode.HALF_UP);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("memberOrderCount", memberOrders.size());
        result.put("nonMemberOrderCount", nonMemberOrders.size());
        result.put("memberRevenue", memberRevenue);
        result.put("nonMemberRevenue", nonMemberRevenue);
        result.put("memberAvgOrder", memberAvgOrder);
        result.put("nonMemberAvgOrder", nonMemberAvgOrder);
        result.put("memberRatio", orders.isEmpty() ? 0
                : Math.round((double) memberOrders.size() / orders.size() * 100));

        return result;
    }

    /**
     * 获取复购率分析
     */
    public Map<String, Object> getRepeatCustomerAnalysis(Long restaurantId, int days) {
        LocalDateTime startTime = LocalDateTime.now().minusDays(days);
        LocalDateTime endTime = LocalDateTime.now();

        // 查询订单
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, startTime)
                        .le(Order::getCreatedAt, endTime)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        // 按用户分组
        Map<String, List<Order>> ordersByUser = orders.stream()
                .collect(Collectors.groupingBy(Order::getOpenid));

        // 计算复购数据
        int totalUsers = ordersByUser.size();
        int repeatUsers = (int) ordersByUser.values().stream()
                .filter(userOrders -> userOrders.size() > 1)
                .count();

        int totalOrders = orders.size();
        int repeatOrders = totalOrders - totalUsers;

        // 复购用户消费分布
        Map<Integer, Long> repeatDistribution = ordersByUser.values().stream()
                .map(List::size)
                .filter(count -> count > 1)
                .collect(Collectors.groupingBy(count -> Math.min(count, 10), Collectors.counting()));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalUsers", totalUsers);
        result.put("repeatUsers", repeatUsers);
        result.put("repeatRate", totalUsers > 0
                ? Math.round((double) repeatUsers / totalUsers * 100) : 0);
        result.put("totalOrders", totalOrders);
        result.put("avgOrdersPerUser", totalUsers > 0
                ? Math.round((double) totalOrders / totalUsers * 10) / 10.0 : 0);
        result.put("repeatDistribution", repeatDistribution);

        return result;
    }

    /**
     * 获取时段热力图数据
     */
    public Map<String, Object> getHourlyHeatmap(Long restaurantId, int days) {
        LocalDateTime startTime = LocalDateTime.now().minusDays(days);
        LocalDateTime endTime = LocalDateTime.now();

        // 查询订单
        List<Order> orders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, startTime)
                        .le(Order::getCreatedAt, endTime)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        // 按星期和小时分组
        Map<Integer, Map<Integer, Long>> heatmap = new HashMap<>();
        for (int dow = 1; dow <= 7; dow++) {
            heatmap.put(dow, new HashMap<>());
            for (int hour = 0; hour < 24; hour++) {
                heatmap.get(dow).put(hour, 0L);
            }
        }

        for (Order order : orders) {
            int dow = order.getCreatedAt().getDayOfWeek().getValue();
            int hour = order.getCreatedAt().getHour();
            heatmap.get(dow).put(hour, heatmap.get(dow).get(hour) + 1);
        }

        // 转换为前端需要的格式
        List<Map<String, Object>> data = new ArrayList<>();
        for (int dow = 1; dow <= 7; dow++) {
            for (int hour = 0; hour < 24; hour++) {
                Map<String, Object> cell = new LinkedHashMap<>();
                cell.put("day", dow);
                cell.put("hour", hour);
                cell.put("value", heatmap.get(dow).get(hour));
                data.add(cell);
            }
        }

        // 找出高峰时段
        int peakDay = 1;
        int peakHour = 12;
        long maxOrders = 0;
        for (Map<String, Object> cell : data) {
            long value = (long) cell.get("value");
            if (value > maxOrders) {
                maxOrders = value;
                peakDay = (int) cell.get("day");
                peakHour = (int) cell.get("hour");
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", data);
        result.put("peakDay", peakDay);
        result.put("peakHour", peakHour);
        result.put("peakOrders", maxOrders);

        return result;
    }

    /**
     * 获取销售对比（环比分析）
     */
    public Map<String, Object> getSalesComparison(Long restaurantId, String period) {
        LocalDateTime currentStart = getStartTime(period);
        LocalDateTime currentEnd = LocalDateTime.now();

        // 计算上期时间
        long daysBetween = java.time.Duration.between(currentStart, currentEnd).toDays();
        LocalDateTime previousStart = currentStart.minusDays(daysBetween);
        LocalDateTime previousEnd = currentStart;

        // 查询本期订单
        List<Order> currentOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, currentStart)
                        .le(Order::getCreatedAt, currentEnd)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        // 查询上期订单
        List<Order> previousOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, previousStart)
                        .le(Order::getCreatedAt, previousEnd)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        // 计算统计数据
        BigDecimal currentRevenue = currentOrders.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal previousRevenue = previousOrders.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 计算增长率
        BigDecimal revenueGrowth = previousRevenue.compareTo(BigDecimal.ZERO) > 0
                ? currentRevenue.subtract(previousRevenue)
                .multiply(BigDecimal.valueOf(100))
                .divide(previousRevenue, 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal orderGrowth = previousOrders.size() > 0
                ? BigDecimal.valueOf(currentOrders.size() - previousOrders.size())
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(previousOrders.size()), 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("currentRevenue", currentRevenue);
        result.put("previousRevenue", previousRevenue);
        result.put("revenueGrowth", revenueGrowth);
        result.put("currentOrders", currentOrders.size());
        result.put("previousOrders", previousOrders.size());
        result.put("orderGrowth", orderGrowth);
        result.put("currentAvgOrder", currentOrders.isEmpty() ? BigDecimal.ZERO
                : currentRevenue.divide(BigDecimal.valueOf(currentOrders.size()), 2, RoundingMode.HALF_UP));
        result.put("previousAvgOrder", previousOrders.isEmpty() ? BigDecimal.ZERO
                : previousRevenue.divide(BigDecimal.valueOf(previousOrders.size()), 2, RoundingMode.HALF_UP));

        return result;
    }

    /**
     * 根据周期获取开始时间
     */
    private LocalDateTime getStartTime(String period) {
        LocalDateTime now = LocalDateTime.now();
        switch (period != null ? period : "today") {
            case "today":
                return now.toLocalDate().atStartOfDay();
            case "week":
                return now.minusWeeks(1);
            case "month":
                return now.minusMonths(1);
            case "quarter":
                return now.minusMonths(3);
            case "year":
                return now.minusYears(1);
            default:
                return now.toLocalDate().atStartOfDay();
        }
    }

    /**
     * 菜品销量统计内部类
     */
    private static class DishSalesStats {
        Long dishId;
        String dishName;
        int quantity;
        BigDecimal revenue = BigDecimal.ZERO;
    }

    /**
     * 菜品毛利统计内部类
     */
    private static class DishProfitStats {
        Long dishId;
        String dishName;
        int quantity;
        BigDecimal revenue = BigDecimal.ZERO;
        BigDecimal cost = BigDecimal.ZERO;
    }
}
