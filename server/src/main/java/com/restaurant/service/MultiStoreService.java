package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.Order;
import com.restaurant.entity.Restaurant;
import com.restaurant.entity.RestaurantGroup;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.mapper.RestaurantGroupMapper;
import com.restaurant.mapper.RestaurantMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 多门店服务 - 连锁管理
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MultiStoreService {

    private final RestaurantGroupMapper groupMapper;
    private final RestaurantMapper restaurantMapper;
    private final OrderMapper orderMapper;

    /**
     * 获取集团列表
     */
    public List<RestaurantGroup> getGroups() {
        return groupMapper.selectList(null);
    }

    /**
     * 创建集团
     */
    public RestaurantGroup createGroup(RestaurantGroup group) {
        group.setStatus(1);
        groupMapper.insert(group);
        return group;
    }

    /**
     * 获取集团下的门店
     */
    public List<Restaurant> getGroupRestaurants(Long groupId) {
        return restaurantMapper.selectList(
                new LambdaQueryWrapper<Restaurant>()
                        .eq(Restaurant::getGroupId, groupId)
                        .orderByAsc(Restaurant::getName));
    }

    /**
     * 获取连锁报表
     */
    public Map<String, Object> getChainReport(Long groupId, String period) {
        List<Restaurant> restaurants = getGroupRestaurants(groupId);

        List<Map<String, Object>> storeReports = new ArrayList<>();
        BigDecimal totalRevenue = BigDecimal.ZERO;
        int totalOrders = 0;

        for (Restaurant restaurant : restaurants) {
            LocalDateTime startTime = getStartTime(period);

            List<Order> orders = orderMapper.selectList(
                    new LambdaQueryWrapper<Order>()
                            .eq(Order::getRestaurantId, restaurant.getId())
                            .ge(Order::getCreatedAt, startTime)
                            .ne(Order::getStatus, 5)); // 排除已取消

            BigDecimal storeRevenue = orders.stream()
                    .map(Order::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            Map<String, Object> storeData = new LinkedHashMap<>();
            storeData.put("restaurantId", restaurant.getId());
            storeData.put("restaurantName", restaurant.getName());
            storeData.put("orderCount", orders.size());
            storeData.put("revenue", storeRevenue);
            storeData.put("avgOrderAmount", orders.isEmpty() ? BigDecimal.ZERO :
                    storeRevenue.divide(BigDecimal.valueOf(orders.size()), 2, RoundingMode.HALF_UP));

            storeReports.add(storeData);
            totalRevenue = totalRevenue.add(storeRevenue);
            totalOrders += orders.size();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("groupId", groupId);
        result.put("period", period);
        result.put("storeCount", restaurants.size());
        result.put("totalRevenue", totalRevenue);
        result.put("totalOrders", totalOrders);
        result.put("stores", storeReports);

        return result;
    }

    /**
     * 获取门店对比
     */
    public Map<String, Object> getStoreComparison(List<Long> restaurantIds, String period) {
        LocalDateTime startTime = getStartTime(period);

        List<Map<String, Object>> comparison = new ArrayList<>();

        for (Long restaurantId : restaurantIds) {
            Restaurant restaurant = restaurantMapper.selectById(restaurantId);
            if (restaurant == null) continue;

            List<Order> orders = orderMapper.selectList(
                    new LambdaQueryWrapper<Order>()
                            .eq(Order::getRestaurantId, restaurantId)
                            .ge(Order::getCreatedAt, startTime)
                            .ne(Order::getStatus, 5));

            BigDecimal revenue = orders.stream()
                    .map(Order::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            Map<String, Object> storeData = new LinkedHashMap<>();
            storeData.put("restaurantId", restaurantId);
            storeData.put("restaurantName", restaurant.getName());
            storeData.put("orderCount", orders.size());
            storeData.put("revenue", revenue);
            comparison.add(storeData);
        }

        return Map.of("comparison", comparison);
    }

    private LocalDateTime getStartTime(String period) {
        LocalDateTime now = LocalDateTime.now();
        return switch (period != null ? period : "today") {
            case "today" -> now.toLocalDate().atStartOfDay();
            case "week" -> now.minusWeeks(1);
            case "month" -> now.minusMonths(1);
            default -> now.toLocalDate().atStartOfDay();
        };
    }
}
