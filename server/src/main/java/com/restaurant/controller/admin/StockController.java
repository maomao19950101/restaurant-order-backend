package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.entity.Ingredient;
import com.restaurant.entity.StockRecord;
import com.restaurant.service.StockService;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 库存控制器 - 食材库存管理
 */
@RestController
@RequestMapping("/api/admin/stock")
@RequiredArgsConstructor
public class StockController {

    private final StockService stockService;

    /**
     * 获取食材列表
     */
    @GetMapping("/ingredients")
    public Result<?> getIngredients(@RequestParam Long restaurantId,
                                     @RequestParam(required = false) String category) {
        List<Ingredient> result = stockService.getIngredients(restaurantId, category);
        return Result.ok(result);
    }

    /**
     * 获取食材详情
     */
    @GetMapping("/ingredient/{id}")
    public Result<?> getIngredient(@PathVariable Long id) {
        Ingredient result = stockService.getIngredient(id);
        return Result.ok(result);
    }

    /**
     * 创建食材
     */
    @Data
    public static class CreateIngredientRequest {
        @NotEmpty(message = "名称不能为空")
        private String name;

        private String category;

        @NotEmpty(message = "单位不能为空")
        private String unit;

        @NotNull(message = "初始库存不能为空")
        private BigDecimal stock;

        private BigDecimal minStock;
        private BigDecimal costPrice;
    }

    @PostMapping("/ingredient")
    public Result<?> createIngredient(@RequestParam Long restaurantId,
                                       @RequestBody CreateIngredientRequest req) {
        Ingredient ingredient = new Ingredient();
        ingredient.setRestaurantId(restaurantId);
        ingredient.setName(req.getName());
        ingredient.setCategory(req.getCategory());
        ingredient.setUnit(req.getUnit());
        ingredient.setStock(req.getStock());
        ingredient.setMinStock(req.getMinStock() != null ? req.getMinStock() : BigDecimal.ZERO);
        ingredient.setCostPrice(req.getCostPrice());

        Ingredient result = stockService.createIngredient(ingredient);
        return Result.ok(result);
    }

    /**
     * 更新食材
     */
    @PutMapping("/ingredient/{id}")
    public Result<?> updateIngredient(@PathVariable Long id,
                                       @RequestBody CreateIngredientRequest req) {
        Ingredient ingredient = stockService.getIngredient(id);
        if (ingredient == null) {
            return Result.error("食材不存在");
        }

        ingredient.setName(req.getName());
        ingredient.setCategory(req.getCategory());
        ingredient.setUnit(req.getUnit());
        ingredient.setMinStock(req.getMinStock());
        ingredient.setCostPrice(req.getCostPrice());

        stockService.updateIngredient(ingredient);
        return Result.ok("更新成功");
    }

    /**
     * 删除食材
     */
    @DeleteMapping("/ingredient/{id}")
    public Result<?> deleteIngredient(@PathVariable Long id) {
        stockService.deleteIngredient(id);
        return Result.ok("删除成功");
    }

    /**
     * 入库
     */
    @Data
    public static class StockInRequest {
        @NotNull(message = "数量不能为空")
        private BigDecimal quantity;

        private String remark;
        private String operator;
    }

    @PostMapping("/ingredient/{id}/in")
    public Result<?> stockIn(@PathVariable Long id, @RequestBody StockInRequest req) {
        stockService.stockIn(id, req.getQuantity(), req.getRemark(), req.getOperator());
        return Result.ok("入库成功");
    }

    /**
     * 出库
     */
    @Data
    public static class StockOutRequest {
        @NotNull(message = "数量不能为空")
        private BigDecimal quantity;

        private String remark;
        private String operator;
    }

    @PostMapping("/ingredient/{id}/out")
    public Result<?> stockOut(@PathVariable Long id, @RequestBody StockOutRequest req) {
        stockService.stockOut(id, req.getQuantity(), req.getRemark(), req.getOperator());
        return Result.ok("出库成功");
    }

    /**
     * 盘点调整
     */
    @Data
    public static class AdjustStockRequest {
        @NotNull(message = "新库存不能为空")
        private BigDecimal newStock;

        private String remark;
        private String operator;
    }

    @PostMapping("/ingredient/{id}/adjust")
    public Result<?> adjustStock(@PathVariable Long id, @RequestBody AdjustStockRequest req) {
        stockService.adjustStock(id, req.getNewStock(), req.getRemark(), req.getOperator());
        return Result.ok("盘点调整成功");
    }

    /**
     * 获取库存变动记录
     */
    @GetMapping("/ingredient/{id}/records")
    public Result<?> getStockRecords(@PathVariable Long id,
                                      @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "10") int size) {
        List<StockRecord> result = stockService.getStockRecords(id, page, size);
        return Result.ok(result);
    }

    /**
     * 获取库存预警列表
     */
    @GetMapping("/alerts")
    public Result<?> getStockAlerts(@RequestParam Long restaurantId) {
        List<Ingredient> result = stockService.getStockAlerts(restaurantId);
        return Result.ok(result);
    }

    /**
     * 获取库存统计
     */
    @GetMapping("/stats")
    public Result<?> getStockStats(@RequestParam Long restaurantId) {
        Map<String, Object> result = stockService.getStockStats(restaurantId);
        return Result.ok(result);
    }
}
