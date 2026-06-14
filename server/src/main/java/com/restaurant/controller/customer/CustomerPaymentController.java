package com.restaurant.controller.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.Order;
import com.restaurant.entity.Payment;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.mapper.PaymentMapper;
import com.restaurant.websocket.OrderNotificationService;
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

    @Data
    public static class PaymentRequest {
        private String orderNo;
    }

    /**
     * 确认支付 (模拟支付)
     */
    @PostMapping("/confirm")
    @Transactional
    public Result<?> confirmPayment(@RequestBody PaymentRequest req) {
        String orderNo = req.getOrderNo();
        if (orderNo == null || orderNo.isEmpty()) {
            throw new BusinessException("订单号不能为空");
        }

        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        // 更新订单状态为已支付、待接单
        order.setPaid(1);
        order.setStatus(0); // 0 待接单
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);

        // 更新或创建支付记录
        Payment payment = paymentMapper.selectOne(
                new LambdaQueryWrapper<Payment>().eq(Payment::getOrderId, order.getId()));
        if (payment == null) {
            payment = new Payment();
            payment.setOrderId(order.getId());
            payment.setAmount(order.getTotalAmount());
            payment.setPaymentMethod("wechat");
            payment.setCreatedAt(LocalDateTime.now());
        }
        payment.setStatus(1); // 1已支付
        payment.setTransactionId("mock_tx_" + UUID.randomUUID().toString().replace("-", ""));
        payment.setPaidAt(LocalDateTime.now());
        if (payment.getId() == null) {
            paymentMapper.insert(payment);
        } else {
            paymentMapper.updateById(payment);
        }

        // 推送通知给商家端
        notificationService.notifyNewOrder(order);

        return Result.ok(payment);
    }

    /**
     * 创建支付记录
     */
    @PostMapping("/create")
    public Result<?> createPayment(@RequestBody PaymentRequest req) {
        String orderNo = req.getOrderNo();
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        Payment payment = paymentMapper.selectOne(
                new LambdaQueryWrapper<Payment>().eq(Payment::getOrderId, order.getId()));
        if (payment == null) {
            payment = new Payment();
            payment.setOrderId(order.getId());
            payment.setAmount(order.getTotalAmount());
            payment.setPaymentMethod("wechat");
            payment.setStatus(0); // 待支付
            payment.setCreatedAt(LocalDateTime.now());
            paymentMapper.insert(payment);
        }
        return Result.ok(payment);
    }

    /**
     * 获取支付状态
     */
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

    /**
     * 取消支付
     */
    @PostMapping("/cancel")
    public Result<?> cancelPayment(@RequestBody PaymentRequest req) {
        // 模拟取消支付
        return Result.ok();
    }
}
