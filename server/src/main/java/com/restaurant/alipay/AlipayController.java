package com.restaurant.alipay;

import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.Order;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.websocket.OrderNotificationService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/customer/payment/alipay")
@RequiredArgsConstructor
public class AlipayController {

    private final AlipayService alipayService;
    private final OrderMapper orderMapper;
    private final OrderNotificationService notificationService;

    @PostMapping("/create")
    public Result<?> createPayment(@RequestBody Map<String, String> req) {
        String orderNo = req.get("orderNo");
        String returnUrl = req.get("returnUrl");
        String currency = req.getOrDefault("currency", "CNY");
        if (orderNo == null || orderNo.isEmpty()) {
            throw new BusinessException("订单号不能为空");
        }
        Map<String, Object> result = alipayService.createPayOrder(orderNo, returnUrl, currency);
        return Result.ok(result);
    }

    @PostMapping("/notify")
    public String handleNotify(HttpServletRequest request) {
        try {
            Map<String, String> params = new LinkedHashMap<>();
            Enumeration<String> names = request.getParameterNames();
            while (names.hasMoreElements()) {
                String name = names.nextElement();
                params.put(name, request.getParameter(name));
            }

            if (!alipayService.verifySign(params)) {
                log.error("Alipay notify sign verification failed");
                return "failure";
            }

            alipayService.handlePaymentCallback(params);

            String orderNo = params.get("out_trade_no");
            Order o = orderMapper.selectOne(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Order>()
                            .eq(Order::getOrderNo, orderNo));
            if (o != null) {
                notificationService.notifyNewOrder(o);
            }

            return "success";
        } catch (Exception e) {
            log.error("Alipay notify error", e);
            return "failure";
        }
    }

    @GetMapping("/return")
    public Result<?> returnUrl(@RequestParam String out_trade_no) {
        return Result.ok(Map.of("orderNo", out_trade_no, "status", "paid"));
    }
}
