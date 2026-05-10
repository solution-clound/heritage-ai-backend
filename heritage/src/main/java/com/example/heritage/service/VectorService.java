package com.example.heritage.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * Redis 向量存储服务
 *
 * 职责：存储和检索非遗知识的向量语义数据
 * 当用户消息包含城市关键词时，先查向量库获取语义上下文，再交给 AI 回答
 *
 * 注意：当前实现为简化版（存储原始文本），生产环境可替换为真实向量检索
 *       （如 Redis Vector / Milvus / Qdrant 等向量数据库）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VectorService {

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String VECTOR_KEY_PREFIX = "heritage:vector:";
    private static final long DEFAULT_TTL_DAYS = 30;

    /**
     * 语义检索（简化版）
     *
     * 实际生产中这里会用向量匹配（如 Redis VSS）：
     *   vector = embed(text) → ANN search → top-k results
     *
     * 当前实现：直接用 Redis GET 读取预存的上下文文本
     *
     * @param text        搜索文本（如"广州 非遗活动"）
     * @param topK        取多少条结果（暂未使用）
     * @return 匹配的上下文文本，没有则返回 null
     */
    public String semanticSearch(String text, Integer topK) {
        if (text == null || text.isBlank()) {
            return null;
        }

        String key = VECTOR_KEY_PREFIX + text.trim().toLowerCase();
        try {
            Object result = redisTemplate.opsForValue().get(key);
            if (result != null) {
                log.info("VectorStore 命中，key={}", key);
                return result.toString();
            }
            log.info("VectorStore 未命中，key={}", key);
            return null;
        } catch (Exception e) {
            log.warn("VectorStore 查询失败：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 存储语义上下文（用于初始化知识库）
     *
     * @param key   索引键
     * @param value 上下文文本内容
     * @param ttlDays 过期天数，默认30天
     */
    public void store(String key, String value, long ttlDays) {
        if (key == null || value == null) return;
        try {
            String fullKey = VECTOR_KEY_PREFIX + key.toLowerCase();
            redisTemplate.opsForValue().set(fullKey, value, ttlDays, TimeUnit.DAYS);
            log.info("VectorStore 写入成功，key={}, ttl={}天", fullKey, ttlDays);
        } catch (Exception e) {
            log.error("VectorStore 写入失败：{}", e.getMessage(), e);
        }
    }

    /**
     * 存储语义上下文（默认30天过期）
     */
    public void store(String key, String value) {
        store(key, value, DEFAULT_TTL_DAYS);
    }

    /**
     * 删除指定 key 的向量数据
     */
    public void delete(String key) {
        if (key == null) return;
        try {
            String fullKey = VECTOR_KEY_PREFIX + key.toLowerCase();
            redisTemplate.delete(fullKey);
            log.info("VectorStore 删除，key={}", fullKey);
        } catch (Exception e) {
            log.error("VectorStore 删除失败：{}", e.getMessage(), e);
        }
    }
}
