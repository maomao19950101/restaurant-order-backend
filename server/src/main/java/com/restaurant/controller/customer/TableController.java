package com.restaurant.controller.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.Result;
import com.restaurant.entity.DiningTable;
import com.restaurant.mapper.DiningTableMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/customer/table")
@RequiredArgsConstructor
public class TableController {

    private final DiningTableMapper tableMapper;

    @GetMapping("/scan")
    public Result<?> scanTable(@RequestParam Long restaurantId, @RequestParam Long tableId) {
        DiningTable table = tableMapper.selectOne(
                new LambdaQueryWrapper<DiningTable>()
                        .eq(DiningTable::getId, tableId)
                        .eq(DiningTable::getRestaurantId, restaurantId));
        if (table == null) return Result.error(404, "桌台不存在");
        return Result.ok(table);
    }
}
