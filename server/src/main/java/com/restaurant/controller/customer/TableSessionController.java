package com.restaurant.controller.customer;

import com.restaurant.common.Result;
import com.restaurant.entity.DiningTable;
import com.restaurant.mapper.DiningTableMapper;
import com.restaurant.service.SharedCartService;
import com.restaurant.websocket.OrderNotificationService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 桌台会话管理 - 多人协同点餐
 * 
 * 流程：
 * 1. 扫码 → POST /join 加入桌台会话
 * 2. 加菜/减菜 → 通过 WebSocket 实时同步
 * 3. 下单 → 任意成员可发起
 */
@RestController
@RequestMapping("/api/customer/table")
@RequiredArgsConstructor
public class TableSessionController {

    private final SharedCartService sharedCartService;
    private final DiningTableMapper tableMapper;
    private final OrderNotificationService notificationService;

    @Data
    public static class JoinRequest {
        private Long restaurantId;
        private Long tableId;
        private String memberId;      // 设备指纹或生成的ID
        private String memberName;    // 可选昵称
    }

    @Data
    public static class CartItemRequest {
        private Long restaurantId;
        private Long tableId;
        private String memberId;
        private String memberName;
        private Long dishId;
        private String dishName;
        private java.math.BigDecimal price;
        private Integer quantity;
        private List<Long> specIds;
        private String specs;
        private String remark;
    }

    @Data
    public static class CartUpdateRequest {
        private Long restaurantId;
        private Long tableId;
        private Long dishId;
        private List<Long> specIds;
        private Integer quantity;
    }

    @Data
    public static class CartRemoveRequest {
        private Long restaurantId;
        private Long tableId;
        private Long dishId;
        private List<Long> specIds;
    }

    /**
     * 加入桌台会话
     */
    @PostMapping("/join")
    public Result<?> joinTable(@RequestBody JoinRequest req) {
        DiningTable table = tableMapper.selectById(req.getTableId());
        if (table == null || !table.getRestaurantId().equals(req.getRestaurantId())) {
            return Result.error(404, "桌台不存在");
        }

        String memberId = req.getMemberId();
        if (memberId == null || memberId.isEmpty()) {
            memberId = "m_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        }
        String memberName = req.getMemberName() != null ? req.getMemberName() : "客人";

        sharedCartService.joinTable(req.getRestaurantId(), req.getTableId(), memberId, memberName);

        // 获取当前购物车状态
        Map<String, Object> cart = sharedCartService.getAllItems(req.getRestaurantId(), req.getTableId());
        Set<String> members = sharedCartService.getOnlineMembers(req.getRestaurantId(), req.getTableId());

        // 通知其他人有新人加入
        notificationService.notifyTableCart(req.getRestaurantId(), req.getTableId(),
                Map.of("type", "MEMBER_JOIN", "memberId", memberId, "memberName", memberName,
                       "onlineCount", members.size()));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("memberId", memberId);
        result.put("memberName", memberName);
        result.put("tableNo", table.getTableNo());
        result.put("cart", cart);
        result.put("onlineMembers", members.size());
        return Result.ok(result);
    }

    /**
     * 离开桌台
     */
    @PostMapping("/leave")
    public Result<?> leaveTable(@RequestBody JoinRequest req) {
        sharedCartService.leaveTable(req.getRestaurantId(), req.getTableId(), req.getMemberId());

        notificationService.notifyTableCart(req.getRestaurantId(), req.getTableId(),
                Map.of("type", "MEMBER_LEAVE", "memberId", req.getMemberId(),
                       "onlineCount", sharedCartService.getOnlineMembers(req.getRestaurantId(), req.getTableId()).size()));
        return Result.ok();
    }

    /**
     * 获取共享购物车
     */
    @GetMapping("/cart")
    public Result<?> getSharedCart(@RequestParam Long restaurantId, @RequestParam Long tableId) {
        Map<String, Object> cart = sharedCartService.getAllItems(restaurantId, tableId);
        return Result.ok(cart);
    }

    /**
     * 添加菜品到共享购物车 (REST fallback, 主要走 WebSocket)
     */
    @PostMapping("/cart/add")
    public Result<?> addToCart(@RequestBody CartItemRequest req) {
        Map<String, Object> cart = sharedCartService.addItem(
                req.getRestaurantId(), req.getTableId(), req.getMemberId(), req.getMemberName(),
                req.getDishId(), req.getDishName(), req.getPrice(), req.getQuantity(),
                req.getSpecIds(), req.getSpecs(), req.getRemark());

        // 广播购物车更新
        notificationService.notifyTableCart(req.getRestaurantId(), req.getTableId(),
                Map.of("type", "CART_UPDATE", "cart", cart, "action", "ADD",
                       "memberId", req.getMemberId(), "memberName", req.getMemberName(),
                       "dishName", req.getDishName()));

        return Result.ok(cart);
    }

    /**
     * 更新菜品数量
     */
    @PostMapping("/cart/update")
    public Result<?> updateCartItem(@RequestBody CartUpdateRequest req) {
        Map<String, Object> cart = sharedCartService.updateItemQuantity(
                req.getRestaurantId(), req.getTableId(), "system",
                req.getDishId(), req.getSpecIds(), req.getQuantity());

        notificationService.notifyTableCart(req.getRestaurantId(), req.getTableId(),
                Map.of("type", "CART_UPDATE", "cart", cart, "action", "UPDATE"));
        return Result.ok(cart);
    }

    /**
     * 移除菜品
     */
    @PostMapping("/cart/remove")
    public Result<?> removeCartItem(@RequestBody CartRemoveRequest req) {
        Map<String, Object> cart = sharedCartService.removeItem(
                req.getRestaurantId(), req.getTableId(), req.getDishId(), req.getSpecIds());

        notificationService.notifyTableCart(req.getRestaurantId(), req.getTableId(),
                Map.of("type", "CART_UPDATE", "cart", cart, "action", "REMOVE"));
        return Result.ok(cart);
    }
}
