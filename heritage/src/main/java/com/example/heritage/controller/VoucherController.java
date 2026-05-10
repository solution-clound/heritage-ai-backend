package com.example.heritage.controller;

import com.example.heritage.common.Result;
import com.example.heritage.entity.Voucher;
import com.example.heritage.service.IVoucherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 优惠券管理控制器（后台商户使用）
 */
@Tag(name = "优惠券管理")
@RestController
@RequestMapping("/voucher")
@Slf4j
public class VoucherController {

    @Resource
    private IVoucherService voucherService;

    /**
     * 查询某商户的所有优惠券
     */
    @Operation(summary = "查询商户优惠券列表")
    @GetMapping("/shop/{shopId}")
    public Result<List<Voucher>> getVouchersByShopId(@PathVariable Long shopId) {
        List<Voucher> vouchers = voucherService.getVouchersByShopId(shopId);
        return Result.success(vouchers);
    }

    /**
     * 查询所有秒杀券（用户侧）
     */
    @Operation(summary = "查询秒杀券列表")
    @GetMapping("/seckill/list")
    public Result<List<Voucher>> getSeckillVouchers() {
        List<Voucher> vouchers = voucherService.getSeckillVouchers();
        return Result.success(vouchers);
    }

    /**
     * 查询所有可领取的普通优惠券（领券中心）
     */
    @Operation(summary = "查询可领取优惠券列表")
    @GetMapping("/available")
    public Result<List<Voucher>> getAvailableVouchers() {
        List<Voucher> vouchers = voucherService.getAvailableVouchers();
        return Result.success(vouchers);
    }

    /**
     * 查询单个优惠券（含秒杀信息）
     */
    @Operation(summary = "查询优惠券详情")
    @GetMapping("/{id}")
    public Result<Voucher> getVoucherDetail(@PathVariable Long id) {
        Voucher voucher = voucherService.getVoucherWithSeckill(id);
        return Result.success(voucher);
    }

    /**
     * 领取优惠券（一人一单）
     */
    @Operation(summary = "领取优惠券")
    @PostMapping("/claim/{voucherId}")
    public Result<Void> claimVoucher(@PathVariable Long voucherId,
                                     @RequestHeader(value = "userId", defaultValue = "1") Long userId) {
        try {
            voucherService.claimVoucher(voucherId, userId);
            return Result.success("领取成功", null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    /**
     * 查询我的优惠券
     */
    @Operation(summary = "查询我的优惠券")
    @GetMapping("/my")
    public Result<List<Voucher>> getMyVouchers(@RequestHeader(value = "userId", defaultValue = "1") Long userId) {
        List<Voucher> vouchers = voucherService.getMyVouchers(userId);
        return Result.success(vouchers);
    }

    /**
     * 后台新增优惠券（含秒杀券）
     */
    @Operation(summary = "新增优惠券")
    @PostMapping
    public Result<Void> addVoucher(@RequestBody Voucher voucher) {
        voucherService.addVoucher(voucher);
        return Result.success("优惠券创建成功", null);
    }

    /**
     * 后台下架优惠券
     */
    @Operation(summary = "下架优惠券")
    @PutMapping("/{id}/offline")
    public Result<Void> offlineVoucher(@PathVariable Long id) {
        Voucher voucher = new Voucher();
        voucher.setId(id);
        voucher.setStatus(0);
        voucherService.updateById(voucher);
        return Result.success("优惠券已下架", null);
    }
}
