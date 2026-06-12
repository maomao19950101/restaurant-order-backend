package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.entity.PrintTask;
import com.restaurant.entity.PrinterConfig;
import com.restaurant.service.PrinterService;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 打印机管理控制器
 */
@RestController
@RequestMapping("/api/admin/printer")
@RequiredArgsConstructor
public class PrinterController {

    private final PrinterService printerService;

    /**
     * 获取打印机列表
     */
    @GetMapping("/list")
    public Result<?> getPrinters(@RequestParam Long restaurantId) {
        List<PrinterConfig> result = printerService.getPrinters(restaurantId);
        return Result.ok(result);
    }

    /**
     * 保存打印机
     */
    @Data
    public static class SavePrinterRequest {
        private Long id;

        @NotEmpty(message = "打印机名称不能为空")
        private String name;

        @NotEmpty(message = "类型不能为空")
        private String type;

        @NotEmpty(message = "地址不能为空")
        private String address;

        private Integer paperWidth;
        private Integer copies;
        private Integer autoPrint;
    }

    @PostMapping("/save")
    public Result<?> savePrinter(@RequestParam Long restaurantId,
                                  @RequestBody SavePrinterRequest req) {
        PrinterConfig printer = new PrinterConfig();
        printer.setId(req.getId());
        printer.setRestaurantId(restaurantId);
        printer.setName(req.getName());
        printer.setType(req.getType());
        printer.setAddress(req.getAddress());
        printer.setPaperWidth(req.getPaperWidth() != null ? req.getPaperWidth() : 80);
        printer.setCopies(req.getCopies() != null ? req.getCopies() : 1);
        printer.setAutoPrint(req.getAutoPrint() != null ? req.getAutoPrint() : 0);
        printer.setStatus(1);

        PrinterConfig result = printerService.savePrinter(printer);
        return Result.ok(result);
    }

    /**
     * 删除打印机
     */
    @DeleteMapping("/{id}")
    public Result<?> deletePrinter(@PathVariable Long id) {
        printerService.deletePrinter(id);
        return Result.ok("删除成功");
    }

    /**
     * 打印订单小票
     */
    @PostMapping("/print/receipt")
    public Result<?> printReceipt(@RequestParam Long printerId,
                                   @RequestParam Long orderId) {
        PrintTask task = printerService.printReceipt(printerId, orderId);
        return Result.ok(task);
    }

    /**
     * 打印厨房单
     */
    @PostMapping("/print/kitchen")
    public Result<?> printKitchenOrder(@RequestParam Long printerId,
                                        @RequestParam Long orderId) {
        PrintTask task = printerService.printKitchenOrder(printerId, orderId);
        return Result.ok(task);
    }

    /**
     * 获取打印任务列表
     */
    @GetMapping("/tasks")
    public Result<?> getPrintTasks(@RequestParam Long restaurantId,
                                    @RequestParam(required = false) Integer status,
                                    @RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "20") int size) {
        List<PrintTask> result = printerService.getPrintTasks(restaurantId, status, page, size);
        return Result.ok(result);
    }

    /**
     * 重试打印任务
     */
    @PostMapping("/task/{id}/retry")
    public Result<?> retryPrintTask(@PathVariable Long id) {
        printerService.retryPrintTask(id);
        return Result.ok("重试成功");
    }
}
