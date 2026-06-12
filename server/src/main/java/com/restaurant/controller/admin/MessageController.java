package com.restaurant.controller.admin;

import com.restaurant.common.Result;
import com.restaurant.entity.MessageLog;
import com.restaurant.entity.SiteMessage;
import com.restaurant.service.MessageService;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 消息管理控制器
 */
@RestController
@RequestMapping("/api/admin/message")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    /**
     * 发送消息
     */
    @Data
    public static class SendMessageRequest {
        @NotEmpty(message = "模板编码不能为空")
        private String templateCode;

        @NotEmpty(message = "接收者不能为空")
        private String receiver;

        private Map<String, String> variables;
    }

    @PostMapping("/send")
    public Result<?> sendMessage(@RequestParam Long restaurantId,
                                  @RequestBody SendMessageRequest req) {
        messageService.sendMessage(restaurantId, req.getTemplateCode(), req.getReceiver(), req.getVariables());
        return Result.ok("发送成功");
    }

    /**
     * 发送站内消息
     */
    @Data
    public static class SendSiteMessageRequest {
        @NotEmpty(message = "用户类型不能为空")
        private String userType;

        @NotEmpty(message = "用户ID不能为空")
        private String userId;

        @NotEmpty(message = "标题不能为空")
        private String title;

        private String content;
        private String type;
        private String refId;
    }

    @PostMapping("/site/send")
    public Result<?> sendSiteMessage(@RequestParam Long restaurantId,
                                      @RequestBody SendSiteMessageRequest req) {
        messageService.sendSiteMessage(restaurantId, req.getUserType(), req.getUserId(),
                req.getTitle(), req.getContent(), req.getType(), req.getRefId());
        return Result.ok("发送成功");
    }

    /**
     * 获取消息发送记录
     */
    @GetMapping("/logs")
    public Result<?> getMessageLogs(@RequestParam Long restaurantId,
                                     @RequestParam(required = false) String type,
                                     @RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "10") int size) {
        List<MessageLog> result = messageService.getMessageLogs(restaurantId, type, page, size);
        return Result.ok(result);
    }
}
