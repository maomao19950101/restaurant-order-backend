package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.entity.MessageLog;
import com.restaurant.entity.MessageTemplate;
import com.restaurant.entity.SiteMessage;
import com.restaurant.mapper.MessageLogMapper;
import com.restaurant.mapper.MessageTemplateMapper;
import com.restaurant.mapper.SiteMessageMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 消息推送服务 - 处理消息发送
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MessageService {

    private final MessageTemplateMapper messageTemplateMapper;
    private final MessageLogMapper messageLogMapper;
    private final SiteMessageMapper siteMessageMapper;

    @Value("${message.enabled:false}")
    private boolean messageEnabled;

    /**
     * 发送消息
     */
    @Transactional
    public void sendMessage(Long restaurantId, String templateCode, String receiver, Map<String, String> variables) {
        // 查询模板
        MessageTemplate template = messageTemplateMapper.selectOne(
                new LambdaQueryWrapper<MessageTemplate>()
                        .eq(MessageTemplate::getCode, templateCode)
                        .and(w -> w.eq(MessageTemplate::getRestaurantId, restaurantId)
                                .or().isNull(MessageTemplate::getRestaurantId))
                        .eq(MessageTemplate::getStatus, 1)
                        .last("LIMIT 1"));

        if (template == null) {
            log.warn("消息模板不存在: {}", templateCode);
            return;
        }

        // 替换变量
        String content = template.getContent();
        if (variables != null) {
            for (Map.Entry<String, String> entry : variables.entrySet()) {
                content = content.replace("{{" + entry.getKey() + "}}", entry.getValue());
            }
        }

        // 记录日志
        MessageLog messageLog = new MessageLog();
        messageLog.setRestaurantId(restaurantId);
        messageLog.setTemplateCode(templateCode);
        messageLog.setType(template.getType());
        messageLog.setReceiver(receiver);
        messageLog.setContent(content);
        messageLog.setStatus(0); // 待发送
        messageLog.setCreatedAt(LocalDateTime.now());
        messageLogMapper.insert(messageLog);

        // 根据类型发送
        try {
            switch (template.getType()) {
                case "wechat":
                    sendWechatMessage(receiver, content, variables);
                    break;
                case "sms":
                    sendSmsMessage(receiver, content);
                    break;
                case "site":
                    // 站内消息已在下面单独处理
                    break;
            }

            // 更新发送状态
            messageLog.setStatus(1);
            messageLog.setSentAt(LocalDateTime.now());
            messageLogMapper.updateById(messageLog);

        } catch (Exception e) {
            log.error("消息发送失败: {}", e.getMessage(), e);
            messageLog.setStatus(2);
            messageLog.setErrorMsg(e.getMessage());
            messageLogMapper.updateById(messageLog);
        }
    }

    /**
     * 发送站内消息
     */
    @Transactional
    public void sendSiteMessage(Long restaurantId, String userType, String userId,
                                 String title, String content, String type, String refId) {
        SiteMessage message = new SiteMessage();
        message.setRestaurantId(restaurantId);
        message.setUserType(userType);
        message.setUserId(userId);
        message.setTitle(title);
        message.setContent(content);
        message.setType(type);
        message.setRefId(refId);
        message.setIsRead(0);
        message.setCreatedAt(LocalDateTime.now());
        siteMessageMapper.insert(message);

        log.info("站内消息已发送: {} - {}", userId, title);
    }

    /**
     * 获取用户站内消息
     */
    public List<SiteMessage> getSiteMessages(String userType, String userId, Integer isRead) {
        LambdaQueryWrapper<SiteMessage> wrapper = new LambdaQueryWrapper<SiteMessage>()
                .eq(SiteMessage::getUserType, userType)
                .eq(SiteMessage::getUserId, userId);

        if (isRead != null) {
            wrapper.eq(SiteMessage::getIsRead, isRead);
        }

        wrapper.orderByDesc(SiteMessage::getCreatedAt);

        return siteMessageMapper.selectList(wrapper);
    }

    /**
     * 获取未读消息数量
     */
    public int getUnreadCount(String userType, String userId) {
        return siteMessageMapper.selectCount(
                new LambdaQueryWrapper<SiteMessage>()
                        .eq(SiteMessage::getUserType, userType)
                        .eq(SiteMessage::getUserId, userId)
                        .eq(SiteMessage::getIsRead, 0)).intValue();
    }

    /**
     * 标记消息已读
     */
    @Transactional
    public void markAsRead(Long messageId) {
        SiteMessage message = siteMessageMapper.selectById(messageId);
        if (message != null) {
            message.setIsRead(1);
            siteMessageMapper.updateById(message);
        }
    }

    /**
     * 标记所有消息已读
     */
    @Transactional
    public void markAllAsRead(String userType, String userId) {
        List<SiteMessage> messages = siteMessageMapper.selectList(
                new LambdaQueryWrapper<SiteMessage>()
                        .eq(SiteMessage::getUserType, userType)
                        .eq(SiteMessage::getUserId, userId)
                        .eq(SiteMessage::getIsRead, 0));

        for (SiteMessage message : messages) {
            message.setIsRead(1);
            siteMessageMapper.updateById(message);
        }
    }

    /**
     * 获取消息发送记录
     */
    public List<MessageLog> getMessageLogs(Long restaurantId, String type, int page, int size) {
        LambdaQueryWrapper<MessageLog> wrapper = new LambdaQueryWrapper<MessageLog>()
                .eq(MessageLog::getRestaurantId, restaurantId);

        if (type != null) {
            wrapper.eq(MessageLog::getType, type);
        }

        wrapper.orderByDesc(MessageLog::getCreatedAt);
        wrapper.last("LIMIT " + size + " OFFSET " + (page - 1) * size);

        return messageLogMapper.selectList(wrapper);
    }

    /**
     * 发送微信模板消息（预留）
     */
    private void sendWechatMessage(String openid, String content, Map<String, String> variables) {
        // TODO: 对接微信模板消息API
        log.info("发送微信消息到 {}: {}", openid, content);
    }

    /**
     * 发送短信（预留）
     */
    private void sendSmsMessage(String phone, String content) {
        // TODO: 对接短信服务商API
        log.info("发送短信到 {}: {}", phone, content);
    }
}
