package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.DiningTable;
import com.restaurant.entity.Order;
import com.restaurant.entity.OrderItem;
import com.restaurant.mapper.DiningTableMapper;
import com.restaurant.mapper.OrderItemMapper;
import com.restaurant.mapper.OrderMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/table-merge")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPER_ADMIN')")
public class AdminTableMergeController {

    private final DiningTableMapper tableMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;

    private static final Map<Long, Set<Long>> mergedTables = new HashMap<>();

    @Data
    public static class MergeRequest {
        private Long primaryTableId;
        private List<Long> tableIds;
    }

    @PostMapping("/merge")
    public Result<?> merge(@RequestParam Long restaurantId, @RequestBody MergeRequest req) {
        if (req.getPrimaryTableId() == null || req.getTableIds() == null || req.getTableIds().isEmpty()) {
            throw new BusinessException("请选择要合并的桌台");
        }

        Set<Long> merged = mergedTables.computeIfAbsent(req.getPrimaryTableId(), k -> new HashSet<>());
        merged.addAll(req.getTableIds());
        merged.remove(req.getPrimaryTableId());

        return Result.ok(Map.of(
                "primaryTableId", req.getPrimaryTableId(),
                "mergedWith", merged));
    }

    @PostMapping("/split")
    public Result<?> split(@RequestParam Long restaurantId,
                           @RequestParam Long primaryTableId,
                           @RequestParam Long mergedTableId) {
        Set<Long> merged = mergedTables.get(primaryTableId);
        if (merged != null) {
            merged.remove(mergedTableId);
            if (merged.isEmpty()) mergedTables.remove(primaryTableId);
        }
        return Result.ok();
    }

    @GetMapping("/merged")
    public Result<?> getMerged(@RequestParam Long restaurantId, @RequestParam Long tableId) {
        Set<Long> merged = mergedTables.getOrDefault(tableId, Collections.emptySet());
        return Result.ok(Map.of("primaryTableId", tableId, "mergedWith", merged));
    }

    @PostMapping("/checkout")
    public Result<?> checkout(@RequestParam Long restaurantId, @RequestBody List<Long> tableIds) {
        List<Order> allOrders = new ArrayList<>();
        for (Long tableId : tableIds) {
            List<Order> orders = orderMapper.selectList(
                    new LambdaQueryWrapper<Order>()
                            .eq(Order::getTableId, tableId)
                            .in(Order::getStatus, 0, 1, 2, 3));
            allOrders.addAll(orders);
        }

        return Result.ok(Map.of(
                "tableIds", tableIds,
                "totalOrders", allOrders.size(),
                "totalAmount", allOrders.stream()
                        .map(Order::getTotalAmount)
                        .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add)));
    }
}
