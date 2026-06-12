package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.Constants;
import com.restaurant.entity.Dish;
import com.restaurant.entity.Order;
import com.restaurant.entity.OrderItem;
import com.restaurant.mapper.DishMapper;
import com.restaurant.mapper.OrderItemMapper;
import com.restaurant.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 智能推荐服务 - 基于历史订单、热门菜品、时段的推荐
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendService {

    private final DishMapper dishMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final PricingService pricingService;

    /**
     * 获取用户个性化推荐
     * @param restaurantId 餐厅ID
     * @param openid 用户openid
     * @param limit 推荐数量
     * @return 推荐菜品列表
     */
    public List<Map<String, Object>> getPersonalRecommendations(Long restaurantId, String openid, int limit) {
        // 1. 获取用户历史订单
        List<Order> userOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .eq(Order::getOpenid, openid)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED)
                        .orderByDesc(Order::getCreatedAt)
                        .last("LIMIT 50"));

        if (userOrders.isEmpty()) {
            // 新用户，返回热门推荐
            return getHotRecommendations(restaurantId, limit);
        }

        // 2. 获取用户点过的菜品
        List<Long> orderIds = userOrders.stream()
                .map(Order::getId)
                .collect(Collectors.toList());

        List<OrderItem> userItems = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .in(OrderItem::getOrderId, orderIds));

        // 统计用户点过的菜品频次
        Map<Long, Integer> dishFrequency = new HashMap<>();
        Map<Long, String> dishNames = new HashMap<>();
        for (OrderItem item : userItems) {
            dishFrequency.merge(item.getDishId(), item.getQuantity(), Integer::sum);
            dishNames.put(item.getDishId(), item.getDishName());
        }

        // 3. 获取用户喜欢的菜品分类
        Set<Long> userDishIds = dishFrequency.keySet();
        List<Dish> userDishes = dishMapper.selectList(
                new LambdaQueryWrapper<Dish>()
                        .in(Dish::getId, userDishIds));

        Map<Long, Long> categoryFrequency = new HashMap<>();
        for (Dish dish : userDishes) {
            categoryFrequency.merge(dish.getCategoryId(),
                    dishFrequency.getOrDefault(dish.getId(), 0L).longValue(), Long::sum);
        }

        // 4. 从喜欢的分类中推荐未点过的菜品
        List<Long> topCategories = categoryFrequency.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
                .limit(3)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        List<Dish> candidates = dishMapper.selectList(
                new LambdaQueryWrapper<Dish>()
                        .eq(Dish::getRestaurantId, restaurantId)
                        .eq(Dish::getStatus, 1)
                        .in(Dish::getCategoryId, topCategories)
                        .notIn(Dish::getId, userDishIds));

        // 5. 按销量排序
        candidates.sort((a, b) -> Integer.compare(
                b.getSales() != null ? b.getSales() : 0,
                a.getSales() != null ? a.getSales() : 0));

        // 6. 如果不够，补充热门菜品
        List<Map<String, Object>> result = convertToRecommendList(candidates, limit, "猜你喜欢");

        if (result.size() < limit) {
            List<Map<String, Object>> hotDishes = getHotRecommendations(restaurantId, limit - result.size());
            // 去重
            Set<Long> existingIds = result.stream()
                    .map(r -> (Long) r.get("id"))
                    .collect(Collectors.toSet());
            for (Map<String, Object> hot : hotDishes) {
                if (!existingIds.contains(hot.get("id"))) {
                    hot.put("reason", "热门推荐");
                    result.add(hot);
                    if (result.size() >= limit) break;
                }
            }
        }

        return result;
    }

    /**
     * 获取热门推荐
     * @param restaurantId 餐厅ID
     * @param limit 推荐数量
     * @return 热门菜品列表
     */
    public List<Map<String, Object>> getHotRecommendations(Long restaurantId, int limit) {
        // 获取最近7天的订单
        LocalDateTime weekAgo = LocalDateTime.now().minusDays(7);
        List<Order> recentOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getRestaurantId, restaurantId)
                        .ge(Order::getCreatedAt, weekAgo)
                        .ne(Order::getStatus, Constants.ORDER_CANCELLED));

        if (recentOrders.isEmpty()) {
            // 没有最近订单，返回销量最高的菜品
            List<Dish> dishes = dishMapper.selectList(
                    new LambdaQueryWrapper<Dish>()
                            .eq(Dish::getRestaurantId, restaurantId)
                            .eq(Dish::getStatus, 1)
                            .orderByDesc(Dish::getSales)
                            .last("LIMIT " + limit));
            return convertToRecommendList(dishes, limit, "热门推荐");
        }

        // 统计最近7天菜品销量
        List<Long> orderIds = recentOrders.stream()
                .map(Order::getId)
                .collect(Collectors.toList());

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .in(OrderItem::getOrderId, orderIds));

        Map<Long, Integer> dishSales = new HashMap<>();
        Map<Long, String> dishNames = new HashMap<>();
        for (OrderItem item : items) {
            dishSales.merge(item.getDishId(), item.getQuantity(), Integer::sum);
            dishNames.put(item.getDishId(), item.getDishName());
        }

        // 排序获取热门菜品
        List<Long> hotDishIds = dishSales.entrySet().stream()
                .sorted(Map.Entry.<Long, Integer>comparingByValue().reversed())
                .limit(limit)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        List<Dish> hotDishes = dishMapper.selectBatchIds(hotDishIds);

        // 按销量排序
        hotDishes.sort((a, b) -> Integer.compare(
                dishSales.getOrDefault(b.getId(), 0),
                dishSales.getOrDefault(a.getId(), 0)));

        return convertToRecommendList(hotDishes, limit, "热门推荐");
    }

    /**
     * 获取时段推荐
     * @param restaurantId 餐厅ID
     * @param limit 推荐数量
     * @return 时段推荐菜品列表
     */
    public List<Map<String, Object>> getTimeBasedRecommendations(Long restaurantId, int limit) {
        int hour = LocalDateTime.now().getHour();

        // 根据时段确定推荐分类
        List<String> keywords = new ArrayList<>();
        if (hour >= 6 && hour < 10) {
            // 早餐时段
            keywords.add("早餐");
            keywords.add("粥");
            keywords.add("包子");
            keywords.add("豆浆");
        } else if (hour >= 11 && hour < 14) {
            // 午餐时段
            keywords.add("套餐");
            keywords.add("快餐");
            keywords.add("盖浇饭");
        } else if (hour >= 17 && hour < 21) {
            // 晚餐时段
            keywords.add("热菜");
            keywords.add("炒菜");
            keywords.add("火锅");
        } else {
            // 其他时段（下午茶、夜宵）
            keywords.add("小吃");
            keywords.add("饮品");
            keywords.add("甜点");
        }

        // 从分类中查找匹配的菜品
        List<Dish> dishes = dishMapper.selectList(
                new LambdaQueryWrapper<Dish>()
                        .eq(Dish::getRestaurantId, restaurantId)
                        .eq(Dish::getStatus, 1)
                        .and(w -> {
                            for (String keyword : keywords) {
                                w.or().like(Dish::getName, keyword);
                            }
                        })
                        .orderByDesc(Dish::getSales)
                        .last("LIMIT " + limit));

        // 如果不够，补充热门菜品
        if (dishes.size() < limit) {
            List<Dish> hotDishes = dishMapper.selectList(
                    new LambdaQueryWrapper<Dish>()
                            .eq(Dish::getRestaurantId, restaurantId)
                            .eq(Dish::getStatus, 1)
                            .notIn(dishes.isEmpty() ? null : Dish::getId,
                                    dishes.stream().map(Dish::getId).collect(Collectors.toList()))
                            .orderByDesc(Dish::getSales)
                            .last("LIMIT " + (limit - dishes.size())));
            dishes.addAll(hotDishes);
        }

        String reason = hour >= 6 && hour < 10 ? "早餐推荐" :
                hour >= 11 && hour < 14 ? "午餐推荐" :
                hour >= 17 && hour < 21 ? "晚餐推荐" : "夜宵推荐";

        return convertToRecommendList(dishes, limit, reason);
    }

    /**
     * 获取新品推荐
     * @param restaurantId 餐厅ID
     * @param limit 推荐数量
     * @return 新品菜品列表
     */
    public List<Map<String, Object>> getNewDishRecommendations(Long restaurantId, int limit) {
        List<Dish> dishes = dishMapper.selectList(
                new LambdaQueryWrapper<Dish>()
                        .eq(Dish::getRestaurantId, restaurantId)
                        .eq(Dish::getStatus, 1)
                        .orderByDesc(Dish::getCreatedAt)
                        .last("LIMIT " + limit));

        return convertToRecommendList(dishes, limit, "新品推荐");
    }

    /**
     * 获取搭配推荐（基于用户购物车）
     * @param restaurantId 餐厅ID
     * @param cartDishIds 购物车中的菜品ID
     * @param limit 推荐数量
     * @return 搭配推荐菜品列表
     */
    public List<Map<String, Object>> getPairingRecommendations(Long restaurantId, List<Long> cartDishIds, int limit) {
        if (cartDishIds == null || cartDishIds.isEmpty()) {
            return getHotRecommendations(restaurantId, limit);
        }

        // 获取购物车菜品的分类
        List<Dish> cartDishes = dishMapper.selectBatchIds(cartDishIds);
        Set<Long> cartCategories = cartDishes.stream()
                .map(Dish::getCategoryId)
                .collect(Collectors.toSet());

        // 从其他分类中推荐
        List<Dish> dishes = dishMapper.selectList(
                new LambdaQueryWrapper<Dish>()
                        .eq(Dish::getRestaurantId, restaurantId)
                        .eq(Dish::getStatus, 1)
                        .notIn(Dish::getId, cartDishIds)
                        .notIn(Dish::getCategoryId, cartCategories)
                        .orderByDesc(Dish::getSales)
                        .last("LIMIT " + limit));

        // 如果不够，从同分类中推荐
        if (dishes.size() < limit) {
            List<Dish> sameCategory = dishMapper.selectList(
                    new LambdaQueryWrapper<Dish>()
                            .eq(Dish::getRestaurantId, restaurantId)
                            .eq(Dish::getStatus, 1)
                            .notIn(Dish::getId, cartDishIds)
                            .in(Dish::getCategoryId, cartCategories)
                            .orderByDesc(Dish::getSales)
                            .last("LIMIT " + (limit - dishes.size())));
            dishes.addAll(sameCategory);
        }

        return convertToRecommendList(dishes, limit, "搭配推荐");
    }

    /**
     * 转换为推荐列表格式
     */
    private List<Map<String, Object>> convertToRecommendList(List<Dish> dishes, int limit, String reason) {
        // 填充动态定价信息
        pricingService.fillPricingInfo(dishes);

        return dishes.stream()
                .limit(limit)
                .map(dish -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", dish.getId());
                    map.put("name", dish.getName());
                    map.put("description", dish.getDescription());
                    map.put("price", dish.getPrice());
                    map.put("currentPrice", dish.getCurrentPrice());
                    map.put("isPeakHour", dish.getIsPeakHour());
                    map.put("priceLabel", dish.getPriceLabel());
                    map.put("image", dish.getImage());
                    map.put("sales", dish.getSales());
                    map.put("reason", reason);
                    return map;
                })
                .collect(Collectors.toList());
    }
}
