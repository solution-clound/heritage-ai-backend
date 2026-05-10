package com.example.heritage.utils;

/**
 * Redis Key 常量池
 */
public class RedisConstants {

    /** 登录验证码 */
    public static final String LOGIN_CODE_KEY = "login:code:";
    public static final Long LOGIN_CODE_TTL = 2L;

    /** 登录用户 Token */
    public static final String LOGIN_USER_KEY = "login:token:";
    public static final Long LOGIN_USER_TTL = 36000L;

    /** 缓存空值 TTL（防缓存穿透） */
    public static final Long CACHE_NULL_TTL = 2L;

    /** 商户缓存 */
    public static final Long CACHE_SHOP_TTL = 30L;
    public static final String CACHE_SHOP_KEY = "cache:shop:";
    public static final String LOCK_SHOP_KEY = "lock:shop:";
    public static final Long LOCK_SHOP_TTL = 10L;

    /** 秒杀库存缓存 Key */
    public static final String SECKILL_STOCK_KEY = "seckill:stock:";
    /** 秒杀券缓存 Key */
    public static final String SECKILL_VOUCHER_KEY = "seckill:voucher:";
    /** 秒杀用户下单标记（一单一券） */
    public static final String SECKILL_USER_KEY = "seckill:user:";
    /** 秒杀分布式锁前缀 */
    public static final String SECKILL_LOCK_KEY = "seckill:lock:";
}
