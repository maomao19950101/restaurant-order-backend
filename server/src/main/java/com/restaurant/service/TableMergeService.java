package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Constants;
import com.restaurant.entity.Order;
import com.restaurant.entity.TableMerge;
import com.restaurant.entity.DiningTable;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.mapper.TableMergeMapper;
import com.restaurant.mapper.DiningTableMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 桌台合并/拆单服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TableMergeService {

    private final TableMergeMapper tableMergeMapper;
    private final DiningTableMapper tableMapper;
    private final OrderMapper orderMapper;

    /**
     * 合并桌台
     */
    @Transactional
    public Map<String, Object> mergeTables(Long restaurantId, Long primaryTableId, List<Long> mergedTableIds) {
        // 验证主桌台
        DiningTable primaryTable = tableMapper.selectById(primaryTableId);
        if (primaryTable == null || !primaryTable.getRestaurantId().equals(restaurantId)) {
            throw new BusinessException("主桌台不存在");
        }

        List<String> mergedTableNos = new ArrayList<>();
        mergedTableNos.add(primaryTable.getTableNo());

        for (Long mergedTableId : mergedTableIds) {
            if (mergedTableId.equals(primaryTableId)) continue;

            DiningTable mergedTable = tableMapper.selectById(mergedTableId);
            if (mergedTable == null || !mergedTable.getRestaurantId().equals(restaurantId)) {
                throw new BusinessException("桌台不存在: " + mergedTableId);
            }

            // 创建合并记录
            TableMerge merge = new TableMerge();
            merge.setRestaurantId(restaurantId);
            merge.setPrimaryTableId(primaryTableId);
            merge.setMergedTableId(mergedTableId);
            merge.setStatus(1);
            tableMergeMapper.insert(merge);

            mergedTableNos.add(mergedTable.getTableNo());
        }

        log.info("桌台合并: {} -> {}", mergedTableNos, primaryTable.getTableNo());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("primaryTableId", primaryTableId);
        result.put("primaryTableNo", primaryTable.getTableNo());
        result.put("mergedTables", mergedTableNos);
        return result;
    }

    /**
     * 拆分桌台
     */
    @Transactional
    public void splitTable(Long restaurantId, Long primaryTableId, Long mergedTableId) {
        TableMerge merge = tableMergeMapper.selectOne(
                new LambdaQueryWrapper<TableMerge>()
                        .eq(TableMerge::getPrimaryTableId, primaryTableId)
                        .eq(TableMerge::getMergedTableId, mergedTableId)
                        .eq(TableMerge::getStatus, 1));

        if (merge == null) {
            throw new BusinessException("合并记录不存在");
        }

        merge.setStatus(0);
        tableMergeMapper.updateById(merge);

        log.info("桌台拆分: {} 从 {}", mergedTableId, primaryTableId);
    }

    /**
     * 获取合并桌台列表
     */
    public List<Map<String, Object>> getMergedTables(Long restaurantId, Long tableId) {
        List<TableMerge> merges = tableMergeMapper.selectList(
                new LambdaQueryWrapper<TableMerge>()
                        .eq(TableMerge::getRestaurantId, restaurantId)
                        .eq(TableMerge::getStatus, 1)
                        .and(w -> w.eq(TableMerge::getPrimaryTableId, tableId)
                                .or()
                                .eq(TableMerge::getMergedTableId, tableId)));

        Set<Long> tableIds = new HashSet<>();
        tableIds.add(tableId);
        for (TableMerge merge : merges) {
            tableIds.add(merge.getPrimaryTableId());
            tableIds.add(merge.getMergedTableId());
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Long id : tableIds) {
            DiningTable table = tableMapper.selectById(id);
            if (table != null) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", table.getId());
                item.put("tableNo", table.getTableNo());
                item.put("seats", table.getSeats());
                item.put("status", table.getStatus());
                result.add(item);
            }
        }

        return result;
    }

    /**
     * 合并桌台结账
     */
    @Transactional
    public Map<String, Object> mergeCheckout(Long restaurantId, List<Long> tableIds) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        int totalOrders = 0;
        List<Map<String, Object>> orderList = new ArrayList<>();

        for (Long tableId : tableIds) {
            List<Order> orders = orderMapper.selectList(
                    new LambdaQueryWrapper<Order>()
                            .eq(Order::getTableId, tableId)
                            .eq(Order::getRestaurantId, restaurantId)
                            .in(Order::getStatus, Constants.ORDER_PENDING, Constants.ORDER_ACCEPTED,
                                    Constants.ORDER_COOKING, Constants.ORDER_SERVED));

            for (Order order : orders) {
                totalAmount = totalAmount.add(order.getTotalAmount());
                totalOrders++;

                Map<String, Object> orderInfo = new LinkedHashMap<>();
                orderInfo.put("orderNo", order.getOrderNo());
                orderInfo.put("amount", order.getTotalAmount());
                orderList.add(orderInfo);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tableIds", tableIds);
        result.put("totalAmount", totalAmount);
        result.put("totalOrders", totalOrders);
        result.put("orders", orderList);
        return result;
    }
}
