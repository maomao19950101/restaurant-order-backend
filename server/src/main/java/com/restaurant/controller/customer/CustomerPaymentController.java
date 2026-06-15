package com.restaurant.controller.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.Order;
import com.restaurant.entity.Payment;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.mapper.PaymentMapper;
import com.restaurant.wechat.WechatPayService;
import com.restaurant.websocket.OrderNotificationService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/customer/payment")
@RequiredArgsConstructor
public class CustomerPaymentController {

    private final OrderMapper orderMapper;
    private final PaymentMapper paymentMapper;
    private final OrderNotificationService notificationService;
    private final WechatPayService wechatPayService;

    @Data
    public static class PaymentRequest {
        private String orderNo;
        private String openid;
    }

    @PostMapping("/create")
    public Result<?> createPayment(@RequestBody PaymentRequest req, HttpServletRequest request) {
        String orderNo = req.getOrderNo();
        if (orderNo == null || orderNo.isEmpty()) {
            throw new BusinessException("订单号不能为空");
        }

        String openid = req.getOpenid();
        String clientIp = request.getRemoteAddr();

        Map<String, Object> result = wechatPayService.createPrepayOrder(orderNo, openid, clientIp);
        return Result.ok(result);
    }

    @PostMapping("/dev-confirm")
    @Transactional
    public Result<?> devConfirmPayment(@RequestBody PaymentRequest req) {
        String orderNo = req.getOrderNo();
        if (orderNo == null || orderNo.isEmpty()) {
            throw new BusinessException("订单号不能为空");
        }

        String transactionId = "mock_tx_" + UUID.randomUUID().toString().replace("-", "");
        wechatPayService.handlePaymentCallback(orderNo, transactionId);

        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order != null) {
            notificationService.notifyNewOrder(order);
        }

        return Result.ok("开发模式：支付已确认");
    }

    @GetMapping("/status/{orderNo}")
    public Result<?> getPaymentStatus(@PathVariable String orderNo) {
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        Payment payment = paymentMapper.selectOne(
                new LambdaQueryWrapper<Payment>().eq(Payment::getOrderId, order.getId()));
        return Result.ok(payment != null ? payment.getStatus() : 0);
    }

    @PostMapping("/cancel")
    public Result<?> cancelPayment(@RequestBody PaymentRequest req) {
        return Result.ok();
    }
}
