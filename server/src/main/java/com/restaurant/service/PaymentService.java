package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Constants;
import com.restaurant.entity.Order;
import com.restaurant.entity.Payment;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.mapper.PaymentMapper;
import com.restaurant.websocket.OrderNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 支付服务 - 处理支付相关业务逻辑
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentMapper paymentMapper;
    private final OrderMapper orderMapper;
    private final OrderNotificationService notificationService;

    @Value("${payment.mode:mock}")
    private String paymentMode;

    @Value("${payment.expire-minutes:15}")
    private int expireMinutes;

    /**
     * 创建支付订单
     * @param orderNo 订单号
     * @return 支付信息
     */
    @Transactional
    public Map<String, Object> createPayment(String orderNo) {
        // 查询订单
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        // 检查订单状态
        if (order.getPaid() == Constants.PAYMENT_PAID) {
            throw new BusinessException("订单已支付");
        }

        // 查询或创建支付记录
        Payment payment = paymentMapper.selectOne(
                new LambdaQueryWrapper<Payment>().eq(Payment::getOrderId, order.getId()));
        if (payment == null) {
            payment = new Payment();
            payment.setOrderId(order.getId());
            payment.setAmount(order.getTotalAmount());
            payment.setPaymentMethod("wechat");
            payment.setStatus(Constants.PAYMENT_PENDING);
            paymentMapper.insert(payment);
        }

        // 根据支付模式返回不同的支付参数
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("orderId", order.getId());
        result.put("amount", order.getTotalAmount());
        result.put("paymentId", payment.getId());
        result.put("paymentMode", paymentMode);
        result.put("expireMinutes", expireMinutes);

        if ("mock".equals(paymentMode)) {
            // 模拟支付：返回模拟支付参数
            result.put("mockPayment", true);
            result.put("message", "模拟支付模式，点击确认即可完成支付");
        } else {
            // 微信支付：调用微信统一下单API，返回支付参数
            // TODO: 对接真实微信支付
            Map<String, Object> wxParams = new LinkedHashMap<>();
            wxParams.put("appId", "wx1234567890abcdef");
            wxParams.put("timeStamp", String.valueOf(System.currentTimeMillis() / 1000));
            wxParams.put("nonceStr", UUID.randomUUID().toString().replace("-", ""));
            wxParams.put("package", "prepay_id=wx" + System.currentTimeMillis());
            wxParams.put("signType", "RSA");
            wxParams.put("paySign", "mock_sign");
            result.put("wxPaymentParams", wxParams);
        }

        return result;
    }

    /**
     * 确认支付（模拟支付用）
     * @param orderNo 订单号
     * @return 支付结果
     */
    @Transactional
    public Map<String, Object> confirmPayment(String orderNo) {
        // 查询订单
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        // 检查订单状态
        if (order.getPaid() == Constants.PAYMENT_PAID) {
            throw new BusinessException("订单已支付");
        }

        // 查询支付记录
        Payment payment = paymentMapper.selectOne(
                new LambdaQueryWrapper<Payment>().eq(Payment::getOrderId, order.getId()));
        if (payment == null) {
            throw new BusinessException("支付记录不存在");
        }

        // 更新支付状态
        payment.setStatus(Constants.PAYMENT_PAID);
        payment.setTransactionId("MOCK_" + System.currentTimeMillis());
        payment.setPaidAt(LocalDateTime.now());
        paymentMapper.updateById(payment);

        // 更新订单状态为待接单
        order.setPaid(Constants.PAYMENT_PAID);
        order.setStatus(Constants.ORDER_PENDING); // 待接单
        orderMapper.updateById(order);

        // 通知厨房有新订单
        notificationService.notifyNewOrder(order);

        log.info("订单 {} 支付成功", orderNo);

        // 返回结果
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("paymentId", payment.getId());
        result.put("status", Constants.PAYMENT_PAID);
        result.put("statusText", "支付成功");
        result.put("paidAt", payment.getPaidAt());
        return result;
    }

    /**
     * 处理微信支付回调（预留）
     * @param notifyData 回调数据
     * @return 处理结果
     */
    @Transactional
    public Map<String, Object> handleWxPaymentNotify(Map<String, Object> notifyData) {
        // TODO: 验证签名、解析数据、更新支付状态
        log.info("收到微信支付回调: {}", notifyData);

        // 预留实现
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("code", "SUCCESS");
        result.put("message", "处理成功");
        return result;
    }

    /**
     * 查询支付状态
     * @param orderNo 订单号
     * @return 支付状态
     */
    public Map<String, Object> getPaymentStatus(String orderNo) {
        // 查询订单
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        // 查询支付记录
        Payment payment = paymentMapper.selectOne(
                new LambdaQueryWrapper<Payment>().eq(Payment::getOrderId, order.getId()));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("orderId", order.getId());
        result.put("amount", order.getTotalAmount());
        result.put("orderStatus", order.getStatus());
        result.put("orderStatusText", Constants.getOrderStatusText(order.getStatus()));

        if (payment != null) {
            result.put("paymentId", payment.getId());
            result.put("paymentStatus", payment.getStatus());
            result.put("paymentStatusText", Constants.getPaymentStatusText(payment.getStatus()));
            result.put("paid", payment.getStatus() == Constants.PAYMENT_PAID);
            result.put("paidAt", payment.getPaidAt());
            result.put("transactionId", payment.getTransactionId());
        } else {
            result.put("paymentStatus", Constants.PAYMENT_PENDING);
            result.put("paymentStatusText", "待支付");
            result.put("paid", false);
        }

        return result;
    }

    /**
     * 取消支付
     * @param orderNo 订单号
     * @return 取消结果
     */
    @Transactional
    public Map<String, Object> cancelPayment(String orderNo) {
        // 查询订单
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        // 检查订单状态
        if (order.getPaid() == Constants.PAYMENT_PAID) {
            throw new BusinessException("订单已支付，无法取消");
        }

        // 更新订单状态为已取消
        order.setStatus(Constants.ORDER_CANCELLED);
        orderMapper.updateById(order);

        log.info("订单 {} 已取消", orderNo);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("status", Constants.ORDER_CANCELLED);
        result.put("statusText", "已取消");
        return result;
    }

    /**
     * 退款（预留）
     * @param orderNo 订单号
     * @return 退款结果
     */
    @Transactional
    public Map<String, Object> refundPayment(String orderNo) {
        // TODO: 对接真实微信退款API
        log.info("订单 {} 申请退款", orderNo);

        // 查询订单
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        // 查询支付记录
        Payment payment = paymentMapper.selectOne(
                new LambdaQueryWrapper<Payment>().eq(Payment::getOrderId, order.getId()));
        if (payment == null || payment.getStatus() != Constants.PAYMENT_PAID) {
            throw new BusinessException("订单未支付，无法退款");
        }

        // 更新支付状态
        payment.setStatus(Constants.PAYMENT_REFUNDED);
        paymentMapper.updateById(payment);

        // 更新订单状态
        order.setPaid(Constants.PAYMENT_PENDING);
        order.setStatus(Constants.ORDER_CANCELLED);
        orderMapper.updateById(order);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("status", Constants.PAYMENT_REFUNDED);
        result.put("statusText", "退款成功");
        return result;
    }
}
