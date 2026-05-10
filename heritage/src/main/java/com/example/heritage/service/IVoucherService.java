package com.example.heritage.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.heritage.entity.Voucher;

import java.util.List;

/**
 * 优惠券 Service
 */
public interface IVoucherService extends IService<Voucher> {

    /**
     * 查询某商户的所有优惠券
     */
    List<Voucher> getVouchersByShopId(Long shopId);

    /**
     * 查询所有秒杀券（带库存+时间）
     */
    List<Voucher> getSeckillVouchers();

    /**
     * 新增优惠券（含秒杀信息）
     */
    void addVoucher(Voucher voucher);

    /**
     * 查询单个优惠券（含秒杀信息）
     */
    Voucher getVoucherWithSeckill(Long voucherId);

    /**
     * 查询所有可领取的普通优惠券
     */
    List<Voucher> getAvailableVouchers();

    /**
     * 领取优惠券（一人一单）
     * @param voucherId 优惠券ID
     * @param userId 用户ID
     * @return 领取结果
     */
    boolean claimVoucher(Long voucherId, Long userId);

    /**
     * 查询用户已领取的优惠券
     * @param userId 用户ID
     * @return 用户已领取的优惠券列表
     */
    List<Voucher> getMyVouchers(Long userId);
}
