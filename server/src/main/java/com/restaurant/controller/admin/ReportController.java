package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 报表控制器 - 数据统计分析
 */
@RestController
@RequestMapping("/api/admin/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    /**
     * 获取营业概览
     */
    @GetMapping("/overview")
    public Result<?> getBusinessOverview(@RequestParam Long restaurantId,
                                          @RequestParam(defaultValue = "today") String period) {
        Map<String, Object> result = reportService.getBusinessOverview(restaurantId, period);
        return Result.ok(result);
    }

    /**
     * 获取销售趋势
     */
    @GetMapping("/trend")
    public Result<?> getSalesTrend(@RequestParam Long restaurantId,
                                    @RequestParam(defaultValue = "7") int days) {
        List<Map<String, Object>> result = reportService.getSalesTrend(restaurantId, days);
        return Result.ok(result);
    }

    /**
     * 获取菜品销量排行
     */
    @GetMapping("/dish-rank")
    public Result<?> getDishSalesRank(@RequestParam Long restaurantId,
                                       @RequestParam(defaultValue = "today") String period,
                                       @RequestParam(defaultValue = "10") int limit) {
        List<Map<String, Object>> result = reportService.getDishSalesRank(restaurantId, period, limit);
        return Result.ok(result);
    }

    /**
     * 获取时段分析
     */
    @GetMapping("/time-analysis")
    public Result<?> getTimeAnalysis(@RequestParam Long restaurantId,
                                      @RequestParam(required = false) String date) {
        Map<String, Object> result = reportService.getTimeAnalysis(restaurantId, date);
        return Result.ok(result);
    }

    /**
     * 获取订单状态分布
     */
    @GetMapping("/order-status")
    public Result<?> getOrderStatusDistribution(@RequestParam Long restaurantId,
                                                 @RequestParam(defaultValue = "today") String period) {
        Map<String, Object> result = reportService.getOrderStatusDistribution(restaurantId, period);
        return Result.ok(result);
    }

    /**
     * 获取桌台使用率
     */
    @GetMapping("/table-usage")
    public Result<?> getTableUsage(@RequestParam Long restaurantId,
                                    @RequestParam(defaultValue = "today") String period) {
        Map<String, Object> result = reportService.getTableUsage(restaurantId, period);
        return Result.ok(result);
    }

    /**
     * 获取会员统计
     */
    @GetMapping("/member-stats")
    public Result<?> getMemberStats(@RequestParam Long restaurantId) {
        Map<String, Object> result = reportService.getMemberStats(restaurantId);
        return Result.ok(result);
    }

    /**
     * 获取菜品毛利分析
     */
    @GetMapping("/dish-profit")
    public Result<?> getDishProfitAnalysis(@RequestParam Long restaurantId,
                                            @RequestParam(defaultValue = "today") String period,
                                            @RequestParam(defaultValue = "10") int limit) {
        List<Map<String, Object>> result = reportService.getDishProfitAnalysis(restaurantId, period, limit);
        return Result.ok(result);
    }

    /**
     * 获取会员消费分析
     */
    @GetMapping("/member-consumption")
    public Result<?> getMemberConsumptionAnalysis(@RequestParam Long restaurantId,
                                                    @RequestParam(defaultValue = "month") String period) {
        Map<String, Object> result = reportService.getMemberConsumptionAnalysis(restaurantId, period);
        return Result.ok(result);
    }

    /**
     * 获取复购率分析
     */
    @GetMapping("/repeat-customer")
    public Result<?> getRepeatCustomerAnalysis(@RequestParam Long restaurantId,
                                                @RequestParam(defaultValue = "30") int days) {
        Map<String, Object> result = reportService.getRepeatCustomerAnalysis(restaurantId, days);
        return Result.ok(result);
    }

    /**
     * 获取时段热力图
     */
    @GetMapping("/heatmap")
    public Result<?> getHourlyHeatmap(@RequestParam Long restaurantId,
                                       @RequestParam(defaultValue = "7") int days) {
        Map<String, Object> result = reportService.getHourlyHeatmap(restaurantId, days);
        return Result.ok(result);
    }

    /**
     * 获取销售对比（环比分析）
     */
    @GetMapping("/comparison")
    public Result<?> getSalesComparison(@RequestParam Long restaurantId,
                                         @RequestParam(defaultValue = "week") String period) {
        Map<String, Object> result = reportService.getSalesComparison(restaurantId, period);
        return Result.ok(result);
    }
}
