package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.entity.ReceiptTemplate;
import com.restaurant.service.ReceiptService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 小票管理控制器
 */
@RestController
@RequestMapping("/api/admin/receipt")
@RequiredArgsConstructor
public class ReceiptController {

    private final ReceiptService receiptService;

    /**
     * 获取小票模板列表
     */
    @GetMapping("/templates")
    public Result<?> getTemplates(@RequestParam Long restaurantId) {
        List<ReceiptTemplate> result = receiptService.getTemplates(restaurantId);
        return Result.ok(result);
    }

    /**
     * 保存小票模板
     */
    @PostMapping("/template")
    public Result<?> saveTemplate(@RequestBody ReceiptTemplate template) {
        ReceiptTemplate result = receiptService.saveTemplate(template);
        return Result.ok(result);
    }

    /**
     * 生成小票预览
     */
    @GetMapping("/preview/{orderId}")
    public Result<?> previewReceipt(@PathVariable Long orderId) {
        String receipt = receiptService.generateReceipt(orderId);
        return Result.ok(Map.of("receipt", receipt));
    }
}
