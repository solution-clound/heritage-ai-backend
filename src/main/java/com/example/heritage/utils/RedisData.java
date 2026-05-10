package com.example.heritage.utils;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * Redis 缓存数据结构（配合逻辑过期时间使用）
 * 用于存储带逻辑过期时间的缓存数据
 */
@Data
public class RedisData<T> {
    private LocalDateTime expireTime; // 逻辑过期时间
    private T data;                   // 实际数据（泛型）
}
