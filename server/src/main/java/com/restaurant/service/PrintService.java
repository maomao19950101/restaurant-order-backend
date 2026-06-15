package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.entity.*;
import com.restaurant.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrintService {

    private final PrinterMapper printerMapper;
    private final CategoryMapper categoryMapper;
    private final DishMapper dishMapper;

    public Map<String, List<Map<String, Object>>> routeItemsToPrinters(Long restaurantId, List<OrderItem> items) {
        List<Printer> printers = printerMapper.selectList(
                new LambdaQueryWrapper<Printer>()
                        .eq(Printer::getRestaurantId, restaurantId)
                        .eq(Printer::getStatus, 1));

        if (printers.isEmpty()) {
            return Map.of("default", items.stream().map(this::itemToMap).collect(Collectors.toList()));
        }

        Printer defaultPrinter = printers.stream()
                .filter(p -> p.getIsDefault() == 1)
                .findFirst()
                .orElse(printers.get(0));

        Map<String, List<Long>> categoryToPrinter = new HashMap<>();
        for (Printer printer : printers) {
            if (printer.getCategories() != null && !printer.getCategories().isEmpty()) {
                for (String catId : printer.getCategories().split(",")) {
                    categoryToPrinter.put(catId.trim(), printer.getId());
                }
            }
        }

        Map<Long, String> dishCategoryMap = new HashMap<>();
        for (OrderItem item : items) {
            if (item.getDishId() != null && !dishCategoryMap.containsKey(item.getDishId())) {
                Dish dish = dishMapper.selectById(item.getDishId());
                if (dish != null) {
                    dishCategoryMap.put(item.getDishId(), String.valueOf(dish.getCategoryId()));
                }
            }
        }

        Map<Long, Printer> printerMap = printers.stream()
                .collect(Collectors.toMap(Printer::getId, p -> p));
        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();

        for (OrderItem item : items) {
            String printerKey = defaultPrinter.getId().toString();
            String catId = dishCategoryMap.get(item.getDishId());
            if (catId != null && categoryToPrinter.containsKey(catId)) {
                printerKey = categoryToPrinter.get(catId);
            }

            result.computeIfAbsent(printerKey, k -> new ArrayList<>()).add(itemToMap(item));
        }

        return result;
    }

    public String generateReceiptContent(String template, Order order, List<OrderItem> items, String tableNo) {
        String content = template;
        content = content.replace("{{orderNo}}", order.getOrderNo() != null ? order.getOrderNo() : "");
        content = content.replace("{{tableNo}}", tableNo != null ? tableNo : "");
        content = content.replace("{{totalAmount}}", order.getTotalAmount() != null ? order.getTotalAmount().toString() : "0.00");
        content = content.replace("{{itemCount}}", String.valueOf(order.getItemCount()));
        content = content.replace("{{createTime}}", order.getCreatedAt() != null ? order.getCreatedAt().toString() : "");
        content = content.replace("{{remark}}", order.getRemark() != null ? order.getRemark() : "");

        StringBuilder itemsStr = new StringBuilder();
        for (OrderItem item : items) {
            itemsStr.append(String.format("%-12s x%-3d ¥%.2f\n",
                    item.getDishName(), item.getQuantity(), item.getSubtotal()));
        }
        content = content.replace("{{items}}", itemsStr.toString());

        return content;
    }

    private Map<String, Object> itemToMap(OrderItem item) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", item.getId());
        map.put("dishName", item.getDishName());
        map.put("quantity", item.getQuantity());
        map.put("price", item.getPrice());
        map.put("subtotal", item.getSubtotal());
        map.put("spec", item.getSpec());
        map.put("remark", item.getRemark());
        return map;
    }
}
