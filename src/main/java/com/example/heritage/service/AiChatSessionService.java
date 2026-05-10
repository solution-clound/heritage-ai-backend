package com.example.heritage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.heritage.entity.AiChatMessage;
import com.example.heritage.entity.AiChatSession;
import com.example.heritage.mapper.AiChatMessageMapper;
import com.example.heritage.mapper.AiChatSessionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiChatSessionService {

    private final AiChatSessionMapper sessionMapper;
    private final AiChatMessageMapper messageMapper;
    private final StringRedisTemplate redisTemplate;

    private static final String REDIS_USER_SESSION_KEY = "ai_chat:user:current_session:";

    /**
     * 获取用户当前会话，没有则创建新会话
     */
    @Transactional
    public String getCurrentOrCreateSession(Long userId) {
        // 先查Redis
        String cachedSessionId = redisTemplate.opsForValue().get(REDIS_USER_SESSION_KEY + userId);
        if (cachedSessionId != null) {
            AiChatSession session = getSessionById(cachedSessionId);
            if (session != null && session.getUserId().equals(userId)) {
                return cachedSessionId;
            }
            redisTemplate.delete(REDIS_USER_SESSION_KEY + userId);
        }

        AiChatSession latestSession = sessionMapper.selectOne(
                new LambdaQueryWrapper<AiChatSession>()
                        .eq(AiChatSession::getUserId, userId)
                        .orderByDesc(AiChatSession::getUpdateTime)
                        .last("LIMIT 1")
        );

        if (latestSession != null) {
            redisTemplate.opsForValue().set(REDIS_USER_SESSION_KEY + userId, latestSession.getSessionId(), Duration.ofDays(30));
            return latestSession.getSessionId();
        }

        return createSession(userId, "新对话");
    }

    /**
     * 创建新会话
     */
    @Transactional
    public String createSession(Long userId, String title) {
        String sessionId = UUID.randomUUID().toString();

        AiChatSession session = AiChatSession.builder()
                .sessionId(sessionId)
                .userId(userId)
                .title(title != null ? title : "新对话")
                .build();

        sessionMapper.insert(session);
        redisTemplate.opsForValue().set(REDIS_USER_SESSION_KEY + userId, sessionId, Duration.ofDays(30));

        log.info("创建新会话，sessionId: {}, userId: {}", sessionId, userId);
        return sessionId;
    }

    /**
     * 获取用户的所有会话列表
     */
    public List<AiChatSession> getSessionList(Long userId) {
        return sessionMapper.selectList(
                new LambdaQueryWrapper<AiChatSession>()
                        .eq(AiChatSession::getUserId, userId)
                        .orderByDesc(AiChatSession::getUpdateTime)
        );
    }

    /**
     * 更新会话标题
     */
    public void updateSessionTitle(String sessionId, String title) {
        sessionMapper.update(null,
                new LambdaUpdateWrapper<AiChatSession>()
                        .eq(AiChatSession::getSessionId, sessionId)
                        .set(AiChatSession::getTitle, title)
                        .set(AiChatSession::getUpdateTime, LocalDateTime.now())
        );
    }

    /**
     * 删除会话
     */
    @Transactional
    public void deleteSession(String sessionId, Long userId) {
        sessionMapper.delete(
                new LambdaQueryWrapper<AiChatSession>()
                        .eq(AiChatSession::getSessionId, sessionId)
                        .eq(AiChatSession::getUserId, userId)
        );
        messageMapper.delete(
                new LambdaQueryWrapper<AiChatMessage>()
                        .eq(AiChatMessage::getSessionId, sessionId)
        );
    }

    /**
     * 更新会话时间（最新消息时间）
     */
    public void updateSessionTime(String sessionId) {
        sessionMapper.update(null,
                new LambdaUpdateWrapper<AiChatSession>()
                        .eq(AiChatSession::getSessionId, sessionId)
                        .set(AiChatSession::getUpdateTime, LocalDateTime.now())
        );
    }

    public boolean isSessionOwnedByUser(String sessionId, Long userId) {
        AiChatSession session = getSessionById(sessionId);
        System.out.println("查询结果session对象: " + session);
        // session 为空，或 session 无 owner（匿名session），或 session 属于当前用户 → 允许
        return session != null && (session.getUserId() == null || session.getUserId().equals(userId));
    }

    private AiChatSession getSessionById(String sessionId) {
        return sessionMapper.selectOne(
                new LambdaQueryWrapper<AiChatSession>()
                        .eq(AiChatSession::getSessionId, sessionId)
        );
    }

    /**
     * 保存消息
     */
    public void saveMessage(String sessionId, String role, String content) {
        AiChatMessage message = AiChatMessage.builder()
                .sessionId(sessionId)
                .role(role)
                .content(content)
                .build();

        messageMapper.insert(message);
        updateSessionTime(sessionId);

        log.debug("保存消息，sessionId: {}, role: {}", sessionId, role);
    }

    /**
     * 获取会话的所有消息
     */
    public List<AiChatMessage> getMessages(String sessionId) {
        return messageMapper.selectList(
                new LambdaQueryWrapper<AiChatMessage>()
                        .eq(AiChatMessage::getSessionId, sessionId)
                        .orderByAsc(AiChatMessage::getCreateTime)
        );
    }
}
