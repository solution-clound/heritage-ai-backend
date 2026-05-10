package com.example.heritage.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.heritage.dto.response.VoucherOrderResponseDTO;
import com.example.heritage.entity.Voucher;
import com.example.heritage.entity.VoucherOrder;
import com.example.heritage.mapper.VoucherOrderMapper;
import com.example.heritage.service.ISeckillVoucherService;
import com.example.heritage.service.IVoucherOrderService;
import com.example.heritage.service.IVoucherService;
import com.example.heritage.utils.RedisConstants;
import com.example.heritage.utils.RedisIdWorker;
import com.example.heritage.utils.SimpleRedisLock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 优惠券订单 Service（秒杀核心逻辑）
 *
 * 高并发优化点：
 * 1. 互斥锁（Mutex Lock）—— 防止缓存击穿
 * 2. 乐观锁（gt stock>0）—— 解决超卖问题
 * 3. 一人一单限制 —— 防重复下单
 * 4. 分布式锁 —— 解决集群并发问题
 */
@Slf4j
@Service
public class VoucherOrderServiceImpl
        extends ServiceImpl<VoucherOrderMapper, VoucherOrder>
        implements IVoucherOrderService {

    @Autowired
    private ISeckillVoucherService seckillVoucherService;

    @Autowired
    private IVoucherService voucherService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private RedisIdWorker redisIdWorker;

    @Override
    public Long seckillOrder(Long userId, Long voucherId) {

        // ========== 1. 一人一单校验（Redis 判断） ==========
        String userKey = RedisConstants.SECKILL_USER_KEY + userId + ":" + voucherId;
        Boolean exists = stringRedisTemplate.hasKey(userKey);
        if (Boolean.TRUE.equals(exists)) {
            throw new RuntimeException("本次活动您已下单，请勿重复购买");
        }

        // ========== 2. 互斥锁查询缓存（防止缓存击穿） ==========
        Voucher voucher = queryWithMutex(voucherId);
        if (voucher == null) {
            throw new RuntimeException("优惠券不存在");
        }

        // ========== 3. 时间校验 ==========
        LocalDateTime now = LocalDateTime.now();
        if (voucher.getBeginTime() != null && now.isBefore(voucher.getBeginTime())) {
            throw new RuntimeException("秒杀未开始");
        }
        if (voucher.getEndTime() != null && now.isAfter(voucher.getEndTime())) {
            throw new RuntimeException("秒杀已结束");
        }

        // ========== 4. 分布式锁（防集群并发） ==========
        String lockKey = RedisConstants.SECKILL_LOCK_KEY + voucherId;
        SimpleRedisLock lock = new SimpleRedisLock(lockKey, stringRedisTemplate);
        boolean isLock = lock.tryLock(10);
        if (!isLock) {
            throw new RuntimeException("系统繁忙，请稍后再试");
        }

        try {
            // ========== 5. 乐观锁扣减库存（防超卖） ==========
            boolean success = seckillVoucherService.update()
                    .setSql("stock = stock - 1")
                    .eq("voucher_id", voucherId)
                    .gt("stock", 0)
                    .update();
            if (!success) {
                throw new RuntimeException("库存不足");
            }

            // ========== 6. 创建订单 ==========
            VoucherOrder order = new VoucherOrder();
            order.setId(redisIdWorker.nextId("order"));
            order.setUserId(userId);
            order.setVoucherId(voucherId);
            order.setShopId(voucher.getShopId());
            order.setPayType(1);
            order.setStatus(1);
            order.setCreateTime(LocalDateTime.now());
            save(order);

            // ========== 7. 标记一人一单（Redis） ==========
            long expireSeconds = 86400L;
            if (voucher.getEndTime() != null) {
                long seconds = java.time.Duration.between(now, voucher.getEndTime()).getSeconds();
                expireSeconds = Math.max(seconds + 86400L, 86400L);
            }
            stringRedisTemplate.opsForValue().set(userKey, "1", expireSeconds, TimeUnit.SECONDS);

            return order.getId();

        } finally {
            lock.unlock();
        }
    }

    @Override
    public List<VoucherOrderResponseDTO> getOrdersByUserId(Long userId) {
        List<VoucherOrder> orders = lambdaQuery()
                .eq(VoucherOrder::getUserId, userId)
                .orderByDesc(VoucherOrder::getCreateTime)
                .list();
        return orders.stream().map(order -> {
            VoucherOrderResponseDTO dto = new VoucherOrderResponseDTO();
            dto.setId(order.getId());
            dto.setVoucherId(order.getVoucherId());
            dto.setShopId(order.getShopId());
            dto.setStatus(order.getStatus());
            dto.setCreateTime(order.getCreateTime());
            return dto;
        }).collect(java.util.stream.Collectors.toList());
    }

    @Override
    public void cancelOrder(Long orderId) {
        VoucherOrder order = getById(orderId);
        if (order == null) return;
        if (order.getStatus() == 1) {
            order.setStatus(4);
            order.setUpdateTime(LocalDateTime.now());
            updateById(order);
        }
    }

    // ==================== 互斥锁查询缓存 ====================
    private Voucher queryWithMutex(Long voucherId) {
        String key = RedisConstants.SECKILL_VOUCHER_KEY + voucherId;
        String json = stringRedisTemplate.opsForValue().get(key);

        if (json != null && !json.isEmpty()) {
            return JSONUtil.toBean(json, Voucher.class);
        }
        if ("".equals(json)) {
            return null;
        }

        String lockKey = "lock:voucher:" + voucherId;
        try {
            boolean isLock = tryLock(lockKey);
            if (!isLock) {
                Thread.sleep(50);
                return queryWithMutex(voucherId);
            }
            Voucher voucher = voucherService.getVoucherWithSeckill(voucherId);
            if (voucher == null) {
                stringRedisTemplate.opsForValue().set(key, "", 2L, TimeUnit.MINUTES);
                return null;
            }
            stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(voucher), 30L, TimeUnit.SECONDS);
            return voucher;
        } catch (InterruptedException e) {
            log.error("互斥锁查询异常", e);
            throw new RuntimeException(e);
        } finally {
            unlock(lockKey);
        }
    }

    private boolean tryLock(String key) {
        Boolean flag = stringRedisTemplate.opsForValue()
                .setIfAbsent(key, "1", 10L, TimeUnit.SECONDS);
        return Boolean.TRUE.equals(flag);
    }

    private void unlock(String key) {
        stringRedisTemplate.delete(key);
    }
}
