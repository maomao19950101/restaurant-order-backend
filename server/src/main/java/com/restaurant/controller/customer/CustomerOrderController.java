package com.restaurant.controller.customer;

import com.restaurant.common.Result;
import com.restaurant.service.OrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/customer/order")
@RequiredArgsConstructor
public class CustomerOrderController {

    private final OrderService orderService;

    @Data
    public static class CreateOrderRequest {
        @NotNull(message = "餐厅ID不能为空")
        private Long restaurantId;

        @NotNull(message = "桌台ID不能为空")
        private Long tableId;

        @NotEmpty(message = "用户标识不能为空")
        private String openid;

        private String remark;

        @NotEmpty(message = "订单项不能为空")
        private List<OrderService.OrderItemReq> items;
    }

    @Data
    public static class SharedOrderRequest {
        @NotNull(message = "餐厅ID不能为空")
        private Long restaurantId;

        @NotNull(message = "桌台ID不能为空")
        private Long tableId;

        @NotEmpty(message = "成员标识不能为空")
        private String memberId;

        private String remark;
    }

    @PostMapping
    public Result<?> createOrder(@Valid @RequestBody CreateOrderRequest req) {
        Map<String, Object> result = orderService.createOrder(
                req.getRestaurantId(),
                req.getTableId(),
                req.getOpenid(),
                req.getRemark(),
                req.getItems()
        );
        return Result.ok(result);
    }

    @PostMapping("/shared")
    public Result<?> createOrderFromSharedCart(@Valid @RequestBody SharedOrderRequest req) {
        Map<String, Object> result = orderService.createOrderFromSharedCart(
                req.getRestaurantId(),
                req.getTableId(),
                req.getMemberId(),
                req.getRemark()
        );
        return Result.ok(result);
    }

    @GetMapping("/{orderNo}")
    public Result<?> getOrder(@PathVariable String orderNo) {
        Map<String, Object> result = orderService.getOrderDetail(orderNo);
        return Result.ok(result);
    }

    @GetMapping("/list")
    public Result<?> getOrderList(@RequestParam String openid,
                                  @RequestParam(defaultValue = "1") @Min(1) int page,
                                  @RequestParam(defaultValue = "10") @Min(1) int size) {
        return Result.ok(orderService.getOrderList(openid, page, size));
    }

    /**
     * 催单
     */
    @Data
    public static class UrgeRequest {
        @NotEmpty(message = "订单号不能为空")
        private String orderNo;
    }

    @PostMapping("/urge")
    public Result<?> urgeOrder(@RequestBody UrgeRequest req) {
        Map<String, Object> result = orderService.urgeOrder(req.getOrderNo());
        return Result.ok(result);
    }

    /**
     * 加菜
     */
    @Data
    public static class AddItemsRequest {
        @NotEmpty(message = "订单号不能为空")
        private String orderNo;

        @NotEmpty(message = "菜品不能为空")
        private List<OrderService.OrderItemReq> items;
    }

    @PostMapping("/add-items")
    public Result<?> addItems(@Valid @RequestBody AddItemsRequest req) {
        Map<String, Object> result = orderService.addItemsToOrder(req.getOrderNo(), req.getItems());
        return Result.ok(result);
    }
}
