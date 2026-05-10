package com.example.heritage.utils;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

/**
 * 基于 Redis 的 ID 生成器
 */
@Component
public class RedisIdWorker {

    private final StringRedisTemplate stringRedisTemplate;

    // 开始时间：2024-01-01 00:00:00
    private static final long EPOCH = LocalDateTime.of(2024, 1, 1, 0, 0, 0)
            .toEpochSecond(ZoneOffset.of("+8")) * 1000;

    private static final long SEQUENCE_BIT = 23;
    private static final long MACHINE_BIT = 10;
    private static final long MAX_MACHINE_ID = ~(-1L << MACHINE_BIT);
    private static final long MAX_SEQUENCE = ~(-1L << SEQUENCE_BIT);

    private long machineId;
    private long sequence = 0L;
    private long lastTimeStamp = -1L;

    public RedisIdWorker(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.machineId = 0; // 默认机器ID，生产环境可通过配置文件注入
    }

    public long nextId(String keyPrefix) {
        long currentTimeStamp = getCurrentTimeMillis();
        if (currentTimeStamp < lastTimeStamp) {
            throw new RuntimeException("时钟回拨，拒绝生成ID");
        }
        if (currentTimeStamp == lastTimeStamp) {
            sequence = (sequence + 1) & MAX_SEQUENCE;
            if (sequence == 0) {
                currentTimeStamp = getNextMillSecond();
            }
        } else {
            sequence = 0L;
        }
        lastTimeStamp = currentTimeStamp;
        return (currentTimeStamp - EPOCH) << SEQUENCE_BIT | (machineId << SEQUENCE_BIT) | sequence;
    }

    public long nextIdWithDate(String keyPrefix) {
        String dateStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"));
        String redisKey = "id:" + keyPrefix + ":" + dateStr;
        Long increment = stringRedisTemplate.opsForValue().increment(redisKey);
        if (increment != null && increment > 999) {
            stringRedisTemplate.expire(redisKey, java.time.Duration.ofSeconds(2));
        }
        return Long.parseLong(dateStr + String.format("%03d", increment == null ? 0 : increment));
    }

    private long getCurrentTimeMillis() {
        return System.currentTimeMillis();
    }

    private long getNextMillSecond() {
        long current = getCurrentTimeMillis();
        while (current <= lastTimeStamp) {
            current = getCurrentTimeMillis();
        }
        return current;
    }
}
