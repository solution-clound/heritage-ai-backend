package com.example.heritage.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.heritage.dto.response.VoucherOrderResponseDTO;
import com.example.heritage.entity.VoucherOrder;

import java.util.List;

/**
 * 优惠券订单 Service
 */
public interface IVoucherOrderService extends IService<VoucherOrder> {

    /**
     * 用户秒杀下单
     */
    Long seckillOrder(Long userId, Long voucherId);

    /**
     * 查询用户的所有优惠券订单
     */
    List<VoucherOrderResponseDTO> getOrdersByUserId(Long userId);

    /**
     * 取消订单（超时未支付）
     */
    void cancelOrder(Long orderId);
}
