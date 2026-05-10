package com.example.heritage.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.heritage.entity.SeckillVoucher;
import com.example.heritage.entity.Voucher;
import com.example.heritage.entity.VoucherOrder;
import com.example.heritage.mapper.SeckillVoucherMapper;
import com.example.heritage.mapper.VoucherMapper;
import com.example.heritage.mapper.VoucherOrderMapper;
import com.example.heritage.service.ISeckillVoucherService;
import com.example.heritage.service.IVoucherService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 优惠券 Service 实现
 */
@Slf4j
@Service
public class VoucherServiceImpl extends ServiceImpl<VoucherMapper, Voucher> implements IVoucherService {

    @Autowired
    private ISeckillVoucherService seckillVoucherService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private VoucherOrderMapper voucherOrderMapper;

    private static final String SECKILL_VOUCHER_KEY = "seckill:voucher:";
    private static final String VOUCHER_CLAIM_KEY = "voucher:claim:";
    private static final long CACHE_TTL = 30L;

    @Override
    public List<Voucher> getVouchersByShopId(Long shopId) {
        return getBaseMapper().selectVouchersByShopId(shopId);
    }

    @Override
    public List<Voucher> getSeckillVouchers() {
        return getBaseMapper().selectSeckillVouchers();
    }

    @Override
    @Transactional
    public void addVoucher(Voucher voucher) {
        save(voucher);
        if (voucher.getType() == 2) {
            SeckillVoucher sv = new SeckillVoucher();
            sv.setVoucherId(voucher.getId());
            sv.setStock(voucher.getStock() != null ? voucher.getStock() : 0);
            sv.setBeginTime(voucher.getBeginTime() != null ? voucher.getBeginTime() : LocalDateTime.now());
            sv.setEndTime(voucher.getEndTime() != null ? voucher.getEndTime() : LocalDateTime.now().plusDays(7));
            seckillVoucherService.save(sv);
        }
    }

    @Override
    public Voucher getVoucherWithSeckill(Long voucherId) {
        Voucher voucher = getById(voucherId);
        if (voucher != null && voucher.getType() == 2) {
            SeckillVoucher sv = seckillVoucherService.getById(voucherId);
            if (sv != null) {
                voucher.setStock(sv.getStock());
                voucher.setBeginTime(sv.getBeginTime());
                voucher.setEndTime(sv.getEndTime());
            }
        }
        return voucher;
    }

    @Override
    public List<Voucher> getAvailableVouchers() {
        // 查找所有可领取的普通优惠券（type=1 正常状态）
        return lambdaQuery()
                .eq(Voucher::getType, 1)
                .eq(Voucher::getStatus, 1)
                .orderByDesc(Voucher::getCreateTime)
                .list();
    }

    @Override
    @Transactional
    public boolean claimVoucher(Long voucherId, Long userId) {
        // 1. 校验优惠券存在且为普通券
        Voucher voucher = getById(voucherId);
        if (voucher == null || voucher.getType() != 1 || voucher.getStatus() != 1) {
            throw new RuntimeException("优惠券不存在或不可领取");
        }

        // 2. 一人一单：检查 Redis 中是否已领取
        String claimKey = VOUCHER_CLAIM_KEY + userId + ":" + voucherId;
        Boolean exists = stringRedisTemplate.hasKey(claimKey);
        if (Boolean.TRUE.equals(exists)) {
            throw new RuntimeException("该优惠券已领取，请勿重复领取");
        }

        // 3. 再查数据库确认（防止 Redis 过期后重复领取）
        int count = voucherOrderMapper.countByUserIdAndVoucherId(userId, voucherId);
        if (count > 0) {
            // 回填 Redis
            stringRedisTemplate.opsForValue().set(claimKey, "1", 30L, TimeUnit.DAYS);
            throw new RuntimeException("该优惠券已领取，请勿重复领取");
        }

        // 4. 创建优惠券领取记录（状态=2 已领取/可用）
        VoucherOrder order = new VoucherOrder();
        order.setId(System.currentTimeMillis()); // 简化ID
        order.setUserId(userId);
        order.setVoucherId(voucherId);
        order.setShopId(voucher.getShopId());
        order.setPayType(1); // 余额/免费
        order.setStatus(2);   // 已领取（可用）
        order.setCreateTime(LocalDateTime.now());
        voucherOrderMapper.insert(order);

        // 5. 标记已领取（Redis，30天有效）
        stringRedisTemplate.opsForValue().set(claimKey, "1", 30L, TimeUnit.DAYS);

        log.info("【领券】用户 {} 领取了优惠券 {}，券名：{}", userId, voucherId, voucher.getTitle());
        return true;
    }

    @Override
    public List<Voucher> getMyVouchers(Long userId) {
        // 查出用户已领取的优惠券ID列表
        List<VoucherOrder> orders = voucherOrderMapper.selectByUserId(userId);
        if (orders == null || orders.isEmpty()) {
            return List.of();
        }
        List<Long> voucherIds = orders.stream()
                .map(VoucherOrder::getVoucherId)
                .toList();
        // 关联查询券的详细信息（排除已删除/下架的）
        List<Voucher> vouchers = lambdaQuery()
                .in(Voucher::getId, voucherIds)
                .eq(Voucher::getStatus, 1)
                .list();
        // 过滤出普通券
        return vouchers.stream()
                .filter(v -> v.getType() == 1 || v.getType() == 2)
                .toList();
    }

    // ==================== 缓存方法（互斥锁 + 逻辑过期） ====================

    public Voucher queryWithMutex(Long voucherId) {
        String key = SECKILL_VOUCHER_KEY + voucherId;
        String json = stringRedisTemplate.opsForValue().get(key);
        if (json != null && !json.isEmpty()) {
            return com.alibaba.fastjson2.JSON.parseObject(json, Voucher.class);
        }
        if ("".equals(json)) {
            return null;
        }
        String lockKey = "lock:voucher:" + voucherId;
        try {
            boolean lock = tryLock(lockKey);
            if (!lock) {
                Thread.sleep(50);
                return queryWithMutex(voucherId);
            }
            Voucher voucher = getVoucherWithSeckill(voucherId);
            if (voucher == null) {
                stringRedisTemplate.opsForValue().set(key, "", 2L, TimeUnit.MINUTES);
                return null;
            }
            stringRedisTemplate.opsForValue().set(key, com.alibaba.fastjson2.JSON.toJSONString(voucher), CACHE_TTL, TimeUnit.SECONDS);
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
