package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/combo")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPER_ADMIN')")
public class AdminComboController {

    private final ComboMapper comboMapper;
    private final ComboItemMapper comboItemMapper;
    private final DishMapper dishMapper;

    @GetMapping("/list")
    public Result<?> list(@RequestParam Long restaurantId) {
        List<Combo> combos = comboMapper.selectList(
                new LambdaQueryWrapper<Combo>()
                        .eq(Combo::getRestaurantId, restaurantId)
                        .orderByDesc(Combo::getCreatedAt));

        List<Map<String, Object>> result = new ArrayList<>();
        for (Combo combo : combos) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", combo.getId());
            item.put("name", combo.getName());
            item.put("description", combo.getDescription());
            item.put("image", combo.getImage());
            item.put("originalPrice", combo.getOriginalPrice());
            item.put("comboPrice", combo.getComboPrice());
            item.put("status", combo.getStatus());
            item.put("createdAt", combo.getCreatedAt());

            List<ComboItem> items = comboItemMapper.selectList(
                    new LambdaQueryWrapper<ComboItem>().eq(ComboItem::getComboId, combo.getId()));
            List<Map<String, Object>> dishList = new ArrayList<>();
            for (ComboItem ci : items) {
                Dish dish = dishMapper.selectById(ci.getDishId());
                if (dish != null) {
                    dishList.add(Map.of(
                            "dishId", ci.getDishId(),
                            "dishName", dish.getName(),
                            "dishImage", dish.getImage() != null ? dish.getImage() : "",
                            "price", dish.getPrice(),
                            "quantity", ci.getQuantity()));
                }
            }
            item.put("items", dishList);
            result.add(item);
        }
        return Result.ok(result);
    }

    @GetMapping("/{id}")
    public Result<?> detail(@PathVariable Long id) {
        Combo combo = comboMapper.selectById(id);
        if (combo == null) throw new BusinessException("套餐不存在");
        List<ComboItem> items = comboItemMapper.selectList(
                new LambdaQueryWrapper<ComboItem>().eq(ComboItem::getComboId, id));
        return Result.ok(Map.of("combo", combo, "items", items));
    }

    @Data
    public static class ComboRequest {
        private String name;
        private String description;
        private String image;
        private BigDecimal originalPrice;
        private BigDecimal comboPrice;
        private List<ComboItemReq> items;
    }

    @Data
    public static class ComboItemReq {
        private Long dishId;
        private Integer quantity;
    }

    @PostMapping("/create")
    @Transactional
    public Result<?> create(@RequestParam Long restaurantId, @RequestBody ComboRequest req) {
        Combo combo = new Combo();
        combo.setRestaurantId(restaurantId);
        combo.setName(req.getName());
        combo.setDescription(req.getDescription());
        combo.setImage(req.getImage());
        combo.setOriginalPrice(req.getOriginalPrice());
        combo.setComboPrice(req.getComboPrice());
        combo.setStatus(1);
        comboMapper.insert(combo);

        if (req.getItems() != null) {
            for (ComboItemReq itemReq : req.getItems()) {
                ComboItem item = new ComboItem();
                item.setComboId(combo.getId());
                item.setDishId(itemReq.getDishId());
                item.setQuantity(itemReq.getQuantity());
                comboItemMapper.insert(item);
            }
        }
        return Result.ok(combo);
    }

    @PutMapping("/{id}")
    @Transactional
    public Result<?> update(@PathVariable Long id, @RequestBody ComboRequest req) {
        Combo combo = comboMapper.selectById(id);
        if (combo == null) throw new BusinessException("套餐不存在");
        if (req.getName() != null) combo.setName(req.getName());
        if (req.getDescription() != null) combo.setDescription(req.getDescription());
        if (req.getImage() != null) combo.setImage(req.getImage());
        if (req.getOriginalPrice() != null) combo.setOriginalPrice(req.getOriginalPrice());
        if (req.getComboPrice() != null) combo.setComboPrice(req.getComboPrice());
        comboMapper.updateById(combo);

        if (req.getItems() != null) {
            comboItemMapper.delete(new LambdaQueryWrapper<ComboItem>().eq(ComboItem::getComboId, id));
            for (ComboItemReq itemReq : req.getItems()) {
                ComboItem item = new ComboItem();
                item.setComboId(id);
                item.setDishId(itemReq.getDishId());
                item.setQuantity(itemReq.getQuantity());
                comboItemMapper.insert(item);
            }
        }
        return Result.ok(combo);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public Result<?> delete(@PathVariable Long id) {
        comboItemMapper.delete(new LambdaQueryWrapper<ComboItem>().eq(ComboItem::getComboId, id));
        comboMapper.deleteById(id);
        return Result.ok();
    }

    @PutMapping("/{id}/status")
    public Result<?> toggleStatus(@PathVariable Long id, @RequestParam Integer status) {
        Combo combo = comboMapper.selectById(id);
        if (combo == null) throw new BusinessException("套餐不存在");
        combo.setStatus(status);
        comboMapper.updateById(combo);
        return Result.ok();
    }
}
