package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.Ingredient;
import com.restaurant.entity.StockRecord;
import com.restaurant.mapper.IngredientMapper;
import com.restaurant.mapper.StockRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 库存服务 - 食材库存管理
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockService {

    private final IngredientMapper ingredientMapper;
    private final StockRecordMapper stockRecordMapper;

    /**
     * 获取食材列表
     */
    public List<Ingredient> getIngredients(Long restaurantId, String category) {
        LambdaQueryWrapper<Ingredient> wrapper = new LambdaQueryWrapper<Ingredient>()
                .eq(Ingredient::getRestaurantId, restaurantId)
                .eq(Ingredient::getStatus, 1);

        if (category != null && !category.isEmpty()) {
            wrapper.eq(Ingredient::getCategory, category);
        }

        wrapper.orderByAsc(Ingredient::getCategory, Ingredient::getName);

        return ingredientMapper.selectList(wrapper);
    }

    /**
     * 获取食材详情
     */
    public Ingredient getIngredient(Long id) {
        return ingredientMapper.selectById(id);
    }

    /**
     * 创建食材
     */
    @Transactional
    public Ingredient createIngredient(Ingredient ingredient) {
        ingredient.setStatus(1);
        ingredient.setCreatedAt(LocalDateTime.now());
        ingredientMapper.insert(ingredient);

        log.info("创建食材: {}", ingredient.getName());
        return ingredient;
    }

    /**
     * 更新食材
     */
    @Transactional
    public void updateIngredient(Ingredient ingredient) {
        ingredientMapper.updateById(ingredient);
    }

    /**
     * 删除食材（软删除）
     */
    @Transactional
    public void deleteIngredient(Long id) {
        Ingredient ingredient = ingredientMapper.selectById(id);
        if (ingredient == null) {
            throw new BusinessException("食材不存在");
        }

        ingredient.setStatus(0);
        ingredientMapper.updateById(ingredient);
    }

    /**
     * 入库
     */
    @Transactional
    public void stockIn(Long ingredientId, BigDecimal quantity, String remark, String operator) {
        Ingredient ingredient = ingredientMapper.selectById(ingredientId);
        if (ingredient == null) {
            throw new BusinessException("食材不存在");
        }

        BigDecimal beforeStock = ingredient.getStock();
        BigDecimal afterStock = beforeStock.add(quantity);

        // 更新库存
        ingredient.setStock(afterStock);
        ingredientMapper.updateById(ingredient);

        // 记录变动
        StockRecord record = new StockRecord();
        record.setIngredientId(ingredientId);
        record.setRestaurantId(ingredient.getRestaurantId());
        record.setType("in");
        record.setQuantity(quantity);
        record.setBeforeStock(beforeStock);
        record.setAfterStock(afterStock);
        record.setRemark(remark);
        record.setOperator(operator);
        stockRecordMapper.insert(record);

        log.info("食材 {} 入库 {}, 库存: {} -> {}", ingredient.getName(), quantity, beforeStock, afterStock);
    }

    /**
     * 出库
     */
    @Transactional
    public void stockOut(Long ingredientId, BigDecimal quantity, String remark, String operator) {
        Ingredient ingredient = ingredientMapper.selectById(ingredientId);
        if (ingredient == null) {
            throw new BusinessException("食材不存在");
        }

        BigDecimal beforeStock = ingredient.getStock();
        if (beforeStock.compareTo(quantity) < 0) {
            throw new BusinessException("库存不足");
        }

        BigDecimal afterStock = beforeStock.subtract(quantity);

        // 更新库存
        ingredient.setStock(afterStock);
        ingredientMapper.updateById(ingredient);

        // 记录变动
        StockRecord record = new StockRecord();
        record.setIngredientId(ingredientId);
        record.setRestaurantId(ingredient.getRestaurantId());
        record.setType("out");
        record.setQuantity(quantity.negate());
        record.setBeforeStock(beforeStock);
        record.setAfterStock(afterStock);
        record.setRemark(remark);
        record.setOperator(operator);
        stockRecordMapper.insert(record);

        log.info("食材 {} 出库 {}, 库存: {} -> {}", ingredient.getName(), quantity, beforeStock, afterStock);
    }

    /**
     * 盘点调整
     */
    @Transactional
    public void adjustStock(Long ingredientId, BigDecimal newStock, String remark, String operator) {
        Ingredient ingredient = ingredientMapper.selectById(ingredientId);
        if (ingredient == null) {
            throw new BusinessException("食材不存在");
        }

        BigDecimal beforeStock = ingredient.getStock();
        BigDecimal quantity = newStock.subtract(beforeStock);

        // 更新库存
        ingredient.setStock(newStock);
        ingredientMapper.updateById(ingredient);

        // 记录变动
        StockRecord record = new StockRecord();
        record.setIngredientId(ingredientId);
        record.setRestaurantId(ingredient.getRestaurantId());
        record.setType("adjust");
        record.setQuantity(quantity);
        record.setBeforeStock(beforeStock);
        record.setAfterStock(newStock);
        record.setRemark(remark);
        record.setOperator(operator);
        stockRecordMapper.insert(record);

        log.info("食材 {} 盘点调整, 库存: {} -> {}", ingredient.getName(), beforeStock, newStock);
    }

    /**
     * 获取库存变动记录
     */
    public List<StockRecord> getStockRecords(Long ingredientId, int page, int size) {
        return stockRecordMapper.selectList(
                new LambdaQueryWrapper<StockRecord>()
                        .eq(StockRecord::getIngredientId, ingredientId)
                        .orderByDesc(StockRecord::getCreatedAt)
                        .last("LIMIT " + size + " OFFSET " + (page - 1) * size));
    }

    /**
     * 获取库存预警列表
     */
    public List<Ingredient> getStockAlerts(Long restaurantId) {
        return ingredientMapper.selectList(
                new LambdaQueryWrapper<Ingredient>()
                        .eq(Ingredient::getRestaurantId, restaurantId)
                        .eq(Ingredient::getStatus, 1)
                        .le(Ingredient::getStock, Ingredient::getMinStock)
                        .orderByAsc(Ingredient::getStock));
    }

    /**
     * 获取库存统计
     */
    public Map<String, Object> getStockStats(Long restaurantId) {
        List<Ingredient> ingredients = ingredientMapper.selectList(
                new LambdaQueryWrapper<Ingredient>()
                        .eq(Ingredient::getRestaurantId, restaurantId)
                        .eq(Ingredient::getStatus, 1));

        int totalItems = ingredients.size();
        int alertItems = (int) ingredients.stream()
                .filter(i -> i.getStock().compareTo(i.getMinStock()) <= 0)
                .count();

        BigDecimal totalValue = ingredients.stream()
                .map(i -> i.getStock().multiply(i.getCostPrice() != null ? i.getCostPrice() : BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalItems", totalItems);
        stats.put("alertItems", alertItems);
        stats.put("totalValue", totalValue);

        return stats;
    }
}
