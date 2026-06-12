package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.service.TableMergeService;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 桌台合并/拆单控制器
 */
@RestController
@RequestMapping("/api/admin/table-merge")
@RequiredArgsConstructor
public class TableMergeController {

    private final TableMergeService tableMergeService;

    /**
     * 合并桌台
     */
    @Data
    public static class MergeRequest {
        @NotNull(message = "主桌台ID不能为空")
        private Long primaryTableId;

        @NotEmpty(message = "请选择要合并的桌台")
        private List<Long> mergedTableIds;
    }

    @PostMapping("/merge")
    public Result<?> mergeTables(@RequestParam Long restaurantId, @RequestBody MergeRequest req) {
        Map<String, Object> result = tableMergeService.mergeTables(restaurantId, req.getPrimaryTableId(), req.getMergedTableIds());
        return Result.ok(result);
    }

    /**
     * 拆分桌台
     */
    @PostMapping("/split")
    public Result<?> splitTable(@RequestParam Long restaurantId,
                                 @RequestParam Long primaryTableId,
                                 @RequestParam Long mergedTableId) {
        tableMergeService.splitTable(restaurantId, primaryTableId, mergedTableId);
        return Result.ok("拆分成功");
    }

    /**
     * 获取合并桌台列表
     */
    @GetMapping("/merged")
    public Result<?> getMergedTables(@RequestParam Long restaurantId, @RequestParam Long tableId) {
        List<Map<String, Object>> result = tableMergeService.getMergedTables(restaurantId, tableId);
        return Result.ok(result);
    }

    /**
     * 合并结账
     */
    @PostMapping("/checkout")
    public Result<?> mergeCheckout(@RequestParam Long restaurantId, @RequestBody List<Long> tableIds) {
        Map<String, Object> result = tableMergeService.mergeCheckout(restaurantId, tableIds);
        return Result.ok(result);
    }
}
