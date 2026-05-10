package com.example.heritage.controller;

import com.example.heritage.common.Result;
import com.example.heritage.dto.command.VoucherOrderCreateCommandDTO;
import com.example.heritage.dto.response.VoucherOrderResponseDTO;
import com.example.heritage.service.IVoucherOrderService;
import com.example.heritage.util.JwtTokenUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 秒杀抢购控制器
 */
@Tag(name = "秒杀抢购")
@RestController
@RequestMapping("/seckill")
@Slf4j
public class SeckillController {

    @Resource
    private IVoucherOrderService voucherOrderService;

    /**
     * 秒杀下单
     */
    @Operation(summary = "秒杀下单")
    @PostMapping
    public Result<Long> seckillOrder(@RequestBody VoucherOrderCreateCommandDTO command) {
        Long userId = JwtTokenUtils.getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        log.info("用户 {} 秒杀下单，优惠券ID：{}", userId, command.getVoucherId());
        try {
            Long orderId = voucherOrderService.seckillOrder(userId, command.getVoucherId());
            return Result.success("秒杀成功，订单ID：" + orderId, orderId);
        } catch (RuntimeException e) {
            log.warn("秒杀失败，用户 {}，原因：{}", userId, e.getMessage());
            return Result.error(e.getMessage());
        }
    }

    /**
     * 查询用户的所有优惠券订单
     */
    @Operation(summary = "查询用户优惠券订单")
    @GetMapping("/orders")
    public Result<List<VoucherOrderResponseDTO>> getMyOrders() {
        Long userId = JwtTokenUtils.getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        List<VoucherOrderResponseDTO> orders = voucherOrderService.getOrdersByUserId(userId);
        return Result.success(orders);
    }
}
