package com.example.heritage.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.common.Result;
import com.example.heritage.entity.UserNotification;
import com.example.heritage.service.EmotionExtractorService;
import com.example.heritage.service.UserNotificationService;
import org.springframework.web.bind.annotation.RequestParam;
import com.example.heritage.util.JwtTokenUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final UserNotificationService notificationService;
    private final EmotionExtractorService emotionExtractorService;

    /**
     * 获取通知列表（分页）
     */
    @GetMapping
    public Result<Page<UserNotification>> getNotifications(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        Long userId = JwtTokenUtils.getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        Page<UserNotification> result = notificationService.getNotifications(userId, page, size);
        return Result.success(result);
    }

    /**
     * 获取未读数量
     */
    @GetMapping("/unread-count")
    public Result<Long> getUnreadCount() {
        Long userId = JwtTokenUtils.getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        long count = notificationService.getUnreadCount(userId);
        return Result.success(count);
    }

    /**
     * 标记单条已读
     */
    @PutMapping("/{id}/read")
    public Result<Void> markAsRead(@PathVariable String id) {
        Long userId = JwtTokenUtils.getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        notificationService.markAsRead(id, userId);
        return Result.success();
    }

    /**
     * 标记全部已读
     */
    @PutMapping("/read-all")
    public Result<Void> markAllAsRead() {
        Long userId = JwtTokenUtils.getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        notificationService.markAllAsRead(userId);
        return Result.success();
    }

    /**
     * 拉取待推送通知（Redis 队列），以 AI 消息形式展示给用户
     * 前端聊天页打开发送此请求
     */
    @GetMapping("/pending-push")
    public Result<List<Map<String, String>>> getPendingPush() {
        Long userId = JwtTokenUtils.getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        try {
            List<Map<String, String>> pushes = emotionExtractorService.dequeueAllPush(userId);
            return Result.success(pushes);
        } catch (Exception e) {
            log.error("【推送拉取】失败 userId={}: {}", userId, e.getMessage(), e);
            return Result.success(java.util.Collections.emptyList());
        }
    }

    /**
     * 【测试接口】手动向指定用户推送一条测试消息
     * 用于测试推送功能是否正常
     *
     * POST /api/notifications/test-push?userId=1&title=xxx&content=xxx
     * 无需登录，直接传 userId 参数即可
     */
    /**
     * 【测试接口】手动向指定用户推送一条测试消息
     * 用于测试推送功能是否正常
     *
     * POST /api/notifications/test-push?userId=1&title=xxx&content=xxx
     * 无需登录，直接传 userId 参数即可
     */
    @PostMapping("/test-push")
    public Result<String> testPush(
            @RequestParam Long userId,
            @RequestParam(defaultValue = "测试推送") String title,
            @RequestParam(defaultValue = "这是一条来自 Heritage 智能助手的测试推送，用于验证推送功能是否正常。如果收到此消息，说明主动推送链路已打通！") String content) {
        if (userId == null) {
            return Result.error("userId 参数不能为空");
        }
        try {
            emotionExtractorService.enqueuePush(
                    userId, "test", title, content, null, "/ai-chat"
            );
            log.info("【测试推送】成功，userId={}, title={}", userId, title);
            return Result.success("推送已加入队列，刷新 AiChat 页面查看");
        } catch (Exception e) {
            log.error("【测试推送】失败 userId={}: {}", userId, e.getMessage(), e);
            return Result.error("推送失败：" + e.getMessage());
        }
    }
}
