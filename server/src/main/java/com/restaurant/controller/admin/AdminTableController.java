package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.DiningTable;
import com.restaurant.mapper.DiningTableMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/admin/table")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPER_ADMIN')")
public class AdminTableController {

    private final DiningTableMapper tableMapper;

    @GetMapping
    public Result<?> list(@RequestParam Long restaurantId) {
        List<DiningTable> tables = tableMapper.selectList(
                new LambdaQueryWrapper<DiningTable>()
                        .eq(DiningTable::getRestaurantId, restaurantId)
                        .orderByAsc(DiningTable::getTableNo));
        return Result.ok(tables);
    }

    @PostMapping
    public Result<?> create(@RequestBody DiningTable table) {
        table.setStatus(0);
        tableMapper.insert(table);
        return Result.ok(table);
    }

    @PutMapping("/{id}")
    public Result<?> update(@PathVariable Long id, @RequestBody DiningTable table) {
        table.setId(id);
        tableMapper.updateById(table);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id) {
        tableMapper.deleteById(id);
        return Result.ok();
    }

    @PostMapping("/{id}/reset")
    public Result<?> reset(@PathVariable Long id) {
        DiningTable table = tableMapper.selectById(id);
        if (table == null) throw new BusinessException("桌台不存在");
        table.setStatus(0);
        tableMapper.updateById(table);
        return Result.ok();
    }
}
