package com.restaurant.controller.customer;

import com.restaurant.common.Result;
import com.restaurant.service.PaymentService;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 支付控制器 - 处理支付相关接口
 */
@Slf4j
@RestController
@RequestMapping("/api/customer/payment")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /**
     * 创建支付订单
     */
    @Data
    public static class CreatePaymentRequest {
        @NotEmpty(message = "订单号不能为空")
        private String orderNo;
    }

    @PostMapping("/create")
    public Result<?> createPayment(@RequestBody CreatePaymentRequest req) {
        Map<String, Object> result = paymentService.createPayment(req.getOrderNo());
        return Result.ok(result);
    }

    /**
     * 确认支付（模拟支付用）
     */
    @Data
    public static class ConfirmPaymentRequest {
        @NotEmpty(message = "订单号不能为空")
        private String orderNo;
    }

    @PostMapping("/confirm")
    public Result<?> confirmPayment(@RequestBody ConfirmPaymentRequest req) {
        Map<String, Object> result = paymentService.confirmPayment(req.getOrderNo());
        return Result.ok(result);
    }

    /**
     * 微信支付回调（预留）
     */
    @PostMapping("/notify")
    public Map<String, Object> handleWxPaymentNotify(@RequestBody Map<String, Object> notifyData) {
        log.info("收到微信支付回调");
        return paymentService.handleWxPaymentNotify(notifyData);
    }

    /**
     * 查询支付状态
     */
    @GetMapping("/status/{orderNo}")
    public Result<?> getPaymentStatus(@PathVariable String orderNo) {
        Map<String, Object> result = paymentService.getPaymentStatus(orderNo);
        return Result.ok(result);
    }

    /**
     * 取消支付
     */
    @Data
    public static class CancelPaymentRequest {
        @NotEmpty(message = "订单号不能为空")
        private String orderNo;
    }

    @PostMapping("/cancel")
    public Result<?> cancelPayment(@RequestBody CancelPaymentRequest req) {
        Map<String, Object> result = paymentService.cancelPayment(req.getOrderNo());
        return Result.ok(result);
    }
}
