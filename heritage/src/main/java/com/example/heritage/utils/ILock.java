package com.example.heritage.utils;

/**
 * 分布式锁接口
 */
public interface ILock {

    /**
     * 尝试获取锁
     * @param timeoutSec 锁过期时间（秒）
     * @return 是否获取成功
     */
    boolean tryLock(long timeoutSec);

    /**
     * 释放锁
     */
    void unlock();
}
