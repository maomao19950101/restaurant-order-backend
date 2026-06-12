package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.Combo;
import com.restaurant.entity.ComboItem;
import com.restaurant.entity.Dish;
import com.restaurant.mapper.ComboItemMapper;
import com.restaurant.mapper.ComboMapper;
import com.restaurant.mapper.DishMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 套餐服务 - 处理套餐相关业务逻辑
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComboService {

    private final ComboMapper comboMapper;
    private final ComboItemMapper comboItemMapper;
    private final DishMapper dishMapper;

    /**
     * 获取餐厅套餐列表
     */
    public List<Combo> getCombos(Long restaurantId) {
        List<Combo> combos = comboMapper.selectList(
                new LambdaQueryWrapper<Combo>()
                        .eq(Combo::getRestaurantId, restaurantId)
                        .eq(Combo::getStatus, 1)
                        .orderByAsc(Combo::getSortOrder));

        // 填充套餐明细
        for (Combo combo : combos) {
            fillComboItems(combo);
        }

        return combos;
    }

    /**
     * 获取套餐详情
     */
    public Combo getCombo(Long id) {
        Combo combo = comboMapper.selectById(id);
        if (combo == null) {
            throw new BusinessException("套餐不存在");
        }
        fillComboItems(combo);
        return combo;
    }

    /**
     * 创建套餐
     */
    @Transactional
    public Combo createCombo(Combo combo, List<ComboItemReq> items) {
        // 计算原价
        BigDecimal originalPrice = BigDecimal.ZERO;
        List<ComboItem> comboItems = new ArrayList<>();

        if (items != null && !items.isEmpty()) {
            for (ComboItemReq itemReq : items) {
                Dish dish = dishMapper.selectById(itemReq.getDishId());
                if (dish == null) {
                    throw new BusinessException("菜品不存在: " + itemReq.getDishId());
                }

                BigDecimal itemPrice = dish.getPrice().multiply(BigDecimal.valueOf(itemReq.getQuantity()));
                originalPrice = originalPrice.add(itemPrice);

                ComboItem comboItem = new ComboItem();
                comboItem.setDishId(dish.getId());
                comboItem.setDishName(dish.getName());
                comboItem.setDishPrice(dish.getPrice());
                comboItem.setQuantity(itemReq.getQuantity());
                comboItems.add(comboItem);
            }
        }

        combo.setOriginalPrice(originalPrice);
        combo.setSales(0);
        comboMapper.insert(combo);

        // 保存套餐明细
        for (ComboItem item : comboItems) {
            item.setComboId(combo.getId());
            comboItemMapper.insert(item);
        }

        combo.setItems(comboItems);
        log.info("创建套餐: {}", combo.getName());
        return combo;
    }

    /**
     * 更新套餐
     */
    @Transactional
    public void updateCombo(Combo combo, List<ComboItemReq> items) {
        Combo existing = comboMapper.selectById(combo.getId());
        if (existing == null) {
            throw new BusinessException("套餐不存在");
        }

        // 更新套餐信息
        if (combo.getName() != null) existing.setName(combo.getName());
        if (combo.getDescription() != null) existing.setDescription(combo.getDescription());
        if (combo.getImage() != null) existing.setImage(combo.getImage());
        if (combo.getComboPrice() != null) existing.setComboPrice(combo.getComboPrice());
        if (combo.getStatus() != null) existing.setStatus(combo.getStatus());
        if (combo.getSortOrder() != null) existing.setSortOrder(combo.getSortOrder());

        // 如果有新的明细，重新计算原价
        if (items != null) {
            // 删除旧明细
            comboItemMapper.delete(
                    new LambdaQueryWrapper<ComboItem>()
                            .eq(ComboItem::getComboId, combo.getId()));

            // 保存新明细
            BigDecimal originalPrice = BigDecimal.ZERO;
            for (ComboItemReq itemReq : items) {
                Dish dish = dishMapper.selectById(itemReq.getDishId());
                if (dish == null) {
                    throw new BusinessException("菜品不存在: " + itemReq.getDishId());
                }

                BigDecimal itemPrice = dish.getPrice().multiply(BigDecimal.valueOf(itemReq.getQuantity()));
                originalPrice = originalPrice.add(itemPrice);

                ComboItem comboItem = new ComboItem();
                comboItem.setComboId(combo.getId());
                comboItem.setDishId(dish.getId());
                comboItem.setDishName(dish.getName());
                comboItem.setDishPrice(dish.getPrice());
                comboItem.setQuantity(itemReq.getQuantity());
                comboItemMapper.insert(comboItem);
            }
            existing.setOriginalPrice(originalPrice);
        }

        comboMapper.updateById(existing);
        log.info("更新套餐: {}", existing.getName());
    }

    /**
     * 删除套餐
     */
    @Transactional
    public void deleteCombo(Long id) {
        // 删除套餐明细
        comboItemMapper.delete(
                new LambdaQueryWrapper<ComboItem>()
                        .eq(ComboItem::getComboId, id));

        // 删除套餐
        comboMapper.deleteById(id);
        log.info("删除套餐: {}", id);
    }

    /**
     * 更新套餐状态
     */
    @Transactional
    public void updateComboStatus(Long id, Integer status) {
        Combo combo = comboMapper.selectById(id);
        if (combo == null) {
            throw new BusinessException("套餐不存在");
        }
        combo.setStatus(status);
        comboMapper.updateById(combo);
    }

    /**
     * 填充套餐明细
     */
    private void fillComboItems(Combo combo) {
        List<ComboItem> items = comboItemMapper.selectList(
                new LambdaQueryWrapper<ComboItem>()
                        .eq(ComboItem::getComboId, combo.getId()));
        combo.setItems(items);

        // 计算节省金额
        if (combo.getOriginalPrice() != null && combo.getComboPrice() != null) {
            combo.setSaveAmount(combo.getOriginalPrice().subtract(combo.getComboPrice()));
        }
    }

    /**
     * 套餐项请求DTO
     */
    @lombok.Data
    public static class ComboItemReq {
        private Long dishId;
        private Integer quantity;
    }
}
