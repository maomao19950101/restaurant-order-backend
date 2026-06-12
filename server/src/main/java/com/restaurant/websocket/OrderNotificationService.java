package com.restaurant.websocket;

import com.restaurant.entity.Order;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderNotificationService {

    private final SimpMessagingTemplate messagingTemplate;

    public void notifyNewOrder(Order order) {
        messagingTemplate.convertAndSend("/topic/admin/orders",
                Map.of("type", "NEW_ORDER", "order", order));
        log.info("推送新订单通知: {}", order.getOrderNo());
    }

    public void notifyKitchen(Long restaurantId, Object data) {
        messagingTemplate.convertAndSend("/topic/kitchen/" + restaurantId, data);
        log.info("推送厨房通知: restaurantId={}", restaurantId);
    }

    public void notifyCustomer(String orderNo, Object data) {
        messagingTemplate.convertAndSend("/topic/order/" + orderNo, data);
        log.info("推送顾客通知: orderNo={}", orderNo);
    }

    /**
     * 推送桌台购物车更新（多人协同）
     */
    public void notifyTableCart(Long restaurantId, Long tableId, Object data) {
        messagingTemplate.convertAndSend("/topic/table/" + restaurantId + ":" + tableId + "/cart", data);
        log.info("推送桌台购物车通知: table={}:{}", restaurantId, tableId);
    }

    /**
     * 推送催单通知到厨房
     */
    public void notifyUrgeOrder(Order order) {
        Map<String, Object> data = Map.of(
                "type", "URGE_ORDER",
                "orderNo", order.getOrderNo(),
                "tableId", order.getTableId(),
                "urgeCount", order.getUrgeCount(),
                "timestamp", System.currentTimeMillis()
        );
        messagingTemplate.convertAndSend("/topic/kitchen/" + order.getRestaurantId(), data);
        messagingTemplate.convertAndSend("/topic/admin/orders", data);
        log.info("推送催单通知: orderNo={}, urgeCount={}", order.getOrderNo(), order.getUrgeCount());
    }

    /**
     * 推送叫号通知到顾客
     */
    public void notifyCallOrder(Order order) {
        Map<String, Object> data = Map.of(
                "type", "CALL_ORDER",
                "orderNo", order.getOrderNo(),
                "tableId", order.getTableId(),
                "timestamp", System.currentTimeMillis()
        );
        messagingTemplate.convertAndSend("/topic/order/" + order.getOrderNo(), data);
        log.info("推送叫号通知: orderNo={}", order.getOrderNo());
    }
}
