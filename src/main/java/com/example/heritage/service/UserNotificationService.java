package com.example.heritage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.entity.UserNotification;
import com.example.heritage.mapper.UserNotificationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserNotificationService {

    private final UserNotificationMapper notificationMapper;

    /**
     * 发送通知（写入数据库，前端轮询或WebSocket拉取）
     */
    @Transactional
    public void pushNotification(Long userId, String type, String title, String content, String targetId, String targetUrl) {
        try {
            UserNotification notification = UserNotification.builder()
                    .userId(userId)
                    .type(type)
                    .title(title)
                    .content(content)
                    .targetId(targetId)
                    .targetUrl(targetUrl)
                    .isRead(0)
                    .pushTime(LocalDateTime.now())
                    .createTime(LocalDateTime.now())
                    .build();
            notificationMapper.insert(notification);
            log.info("【通知推送】已发送通知给用户{}，标题：{}", userId, title);
        } catch (Exception e) {
            log.error("【通知推送】发送失败，userId={}, error={}", userId, e.getMessage(), e);
        }
    }

    /**
     * 分页获取用户通知列表（未读优先）
     */
    public Page<UserNotification> getNotifications(Long userId, int page, int size) {
        Page<UserNotification> p = new Page<>(page, size);
        LambdaQueryWrapper<UserNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserNotification::getUserId, userId)
                .orderByDesc(UserNotification::getIsRead)   // 未读在前
                .orderByDesc(UserNotification::getPushTime); // 最新在前
        return notificationMapper.selectPage(p, wrapper);
    }

    /**
     * 获取未读通知数量
     */
    public long getUnreadCount(Long userId) {
        LambdaQueryWrapper<UserNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getIsRead, 0);
        return notificationMapper.selectCount(wrapper);
    }

    /**
     * 标记单条通知为已读
     */
    @Transactional
    public void markAsRead(String notificationId, Long userId) {
        LambdaQueryWrapper<UserNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserNotification::getId, notificationId)
                .eq(UserNotification::getUserId, userId);
        UserNotification notification = notificationMapper.selectOne(wrapper);
        if (notification != null && notification.getIsRead() == 0) {
            notification.setIsRead(1);
            notificationMapper.updateById(notification);
        }
    }

    /**
     * 标记所有通知为已读
     */
    @Transactional
    public void markAllAsRead(Long userId) {
        UserNotification update = new UserNotification();
        update.setIsRead(1);
        LambdaQueryWrapper<UserNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getIsRead, 0);
        notificationMapper.update(update, wrapper);
    }

    /**
     * 检查用户今天是否已收到活动推送（避免重复推送）
     */
    public boolean hasPushToday(Long userId, String type) {
        LocalDateTime startOfDay = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
        LambdaQueryWrapper<UserNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getType, type)
                .ge(UserNotification::getPushTime, startOfDay);
        return notificationMapper.selectCount(wrapper) > 0;
    }
}
