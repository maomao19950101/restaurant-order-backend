package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.Order;
import com.restaurant.entity.OrderItem;
import com.restaurant.entity.Printer;
import com.restaurant.mapper.OrderItemMapper;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.mapper.PrinterMapper;
import com.restaurant.service.PrintService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/printer")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPER_ADMIN')")
public class PrinterController {

    private final PrinterMapper printerMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final PrintService printService;

    @GetMapping
    public Result<?> list(@RequestParam Long restaurantId) {
        List<Printer> printers = printerMapper.selectList(
                new LambdaQueryWrapper<Printer>()
                        .eq(Printer::getRestaurantId, restaurantId)
                        .orderByAsc(Printer::getId));
        return Result.ok(printers);
    }

    @PostMapping
    public Result<?> create(@RequestBody Printer req) {
        if (req.getIsDefault() != null && req.getIsDefault() == 1) {
            clearDefault(req.getRestaurantId());
        }
        printerMapper.insert(req);
        return Result.ok(req);
    }

    @PutMapping("/{id}")
    public Result<?> update(@PathVariable Long id, @RequestBody Printer req) {
        Printer existing = printerMapper.selectById(id);
        if (existing == null) throw new BusinessException("打印机不存在");

        req.setId(id);
        if (req.getIsDefault() != null && req.getIsDefault() == 1) {
            clearDefault(existing.getRestaurantId());
        }
        printerMapper.updateById(req);
        return Result.ok(req);
    }

    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id) {
        printerMapper.deleteById(id);
        return Result.ok();
    }

    @PostMapping("/{id}/test")
    public Result<?> testPrint(@PathVariable Long id) {
        Printer printer = printerMapper.selectById(id);
        if (printer == null) throw new BusinessException("打印机不存在");
        return Result.ok("测试打印已发送到: " + printer.getName());
    }

    @GetMapping("/route/{orderId}")
    public Result<?> routeOrder(@PathVariable Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) throw new BusinessException("订单不存在");

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId));

        Map<String, List<Map<String, Object>>> routed = printService.routeItemsToPrinters(
                order.getRestaurantId(), items);

        return Result.ok(routed);
    }

    private void clearDefault(Long restaurantId) {
        Printer defaultPrinter = printerMapper.selectOne(
                new LambdaQueryWrapper<Printer>()
                        .eq(Printer::getRestaurantId, restaurantId)
                        .eq(Printer::getIsDefault, 1));
        if (defaultPrinter != null) {
            defaultPrinter.setIsDefault(0);
            printerMapper.updateById(defaultPrinter);
        }
    }
}
