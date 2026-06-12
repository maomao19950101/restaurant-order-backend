package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.entity.Combo;
import com.restaurant.service.ComboService;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * 套餐管理控制器
 */
@RestController
@RequestMapping("/api/admin/combo")
@RequiredArgsConstructor
public class ComboController {

    private final ComboService comboService;

    /**
     * 获取套餐列表
     */
    @GetMapping("/list")
    public Result<?> getCombos(@RequestParam Long restaurantId) {
        List<Combo> result = comboService.getCombos(restaurantId);
        return Result.ok(result);
    }

    /**
     * 获取套餐详情
     */
    @GetMapping("/{id}")
    public Result<?> getCombo(@PathVariable Long id) {
        Combo result = comboService.getCombo(id);
        return Result.ok(result);
    }

    /**
     * 创建套餐
     */
    @Data
    public static class CreateComboRequest {
        @NotEmpty(message = "套餐名称不能为空")
        private String name;

        private String description;
        private String image;

        @NotNull(message = "套餐价不能为空")
        private BigDecimal comboPrice;

        private Integer sortOrder;
        private List<ComboService.ComboItemReq> items;
    }

    @PostMapping("/create")
    public Result<?> createCombo(@RequestParam Long restaurantId,
                                  @RequestBody CreateComboRequest req) {
        Combo combo = new Combo();
        combo.setRestaurantId(restaurantId);
        combo.setName(req.getName());
        combo.setDescription(req.getDescription());
        combo.setImage(req.getImage());
        combo.setComboPrice(req.getComboPrice());
        combo.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0);

        Combo result = comboService.createCombo(combo, req.getItems());
        return Result.ok(result);
    }

    /**
     * 更新套餐
     */
    @Data
    public static class UpdateComboRequest {
        private String name;
        private String description;
        private String image;
        private BigDecimal comboPrice;
        private Integer sortOrder;
        private Integer status;
        private List<ComboService.ComboItemReq> items;
    }

    @PutMapping("/{id}")
    public Result<?> updateCombo(@PathVariable Long id,
                                  @RequestBody UpdateComboRequest req) {
        Combo combo = new Combo();
        combo.setId(id);
        combo.setName(req.getName());
        combo.setDescription(req.getDescription());
        combo.setImage(req.getImage());
        combo.setComboPrice(req.getComboPrice());
        combo.setSortOrder(req.getSortOrder());
        combo.setStatus(req.getStatus());

        comboService.updateCombo(combo, req.getItems());
        return Result.ok("更新成功");
    }

    /**
     * 删除套餐
     */
    @DeleteMapping("/{id}")
    public Result<?> deleteCombo(@PathVariable Long id) {
        comboService.deleteCombo(id);
        return Result.ok("删除成功");
    }

    /**
     * 更新套餐状态
     */
    @PutMapping("/{id}/status")
    public Result<?> updateComboStatus(@PathVariable Long id,
                                        @RequestParam Integer status) {
        comboService.updateComboStatus(id, status);
        return Result.ok("状态更新成功");
    }
}
