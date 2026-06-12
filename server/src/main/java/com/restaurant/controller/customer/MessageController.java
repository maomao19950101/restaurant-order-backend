package com.restaurant.controller.customer;

import com.restaurant.common.Result;
import com.restaurant.entity.SiteMessage;
import com.restaurant.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 顾客端消息控制器
 */
@RestController
@RequestMapping("/api/customer/message")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    /**
     * 获取站内消息
     */
    @GetMapping("/list")
    public Result<?> getSiteMessages(@RequestParam String openid,
                                      @RequestParam(required = false) Integer isRead) {
        List<SiteMessage> result = messageService.getSiteMessages("customer", openid, isRead);
        return Result.ok(result);
    }

    /**
     * 获取未读消息数量
     */
    @GetMapping("/unread-count")
    public Result<?> getUnreadCount(@RequestParam String openid) {
        int count = messageService.getUnreadCount("customer", openid);
        return Result.ok(Map.of("count", count));
    }

    /**
     * 标记消息已读
     */
    @PostMapping("/{id}/read")
    public Result<?> markAsRead(@PathVariable Long id) {
        messageService.markAsRead(id);
        return Result.ok("标记成功");
    }

    /**
     * 标记所有消息已读
     */
    @PostMapping("/read-all")
    public Result<?> markAllAsRead(@RequestParam String openid) {
        messageService.markAllAsRead("customer", openid);
        return Result.ok("标记成功");
    }
}
