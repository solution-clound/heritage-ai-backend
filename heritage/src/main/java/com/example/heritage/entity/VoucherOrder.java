package com.example.heritage.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 优惠券订单表
 * 记录用户购买/领取优惠券的订单（秒杀场景）
 * status: 1=待支付 2=已支付 3=已核销 4=已取消 5=退款中 6=已退款
 */
@Data
@TableName("tb_voucher_order")
public class VoucherOrder implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 订单ID（使用 RedisIdWorker 生成） */
    @TableId(type = IdType.INPUT)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 优惠券ID */
    private Long voucherId;

    /** 商户ID */
    private Long shopId;

    /** 支付方式：1=余额 2=支付宝 3=微信 */
    private Integer payType;

    /** 订单状态 */
    private Integer status;

    /** 下单时间 */
    private LocalDateTime createTime;

    /** 支付时间 */
    private LocalDateTime payTime;

    /** 核销时间 */
    private LocalDateTime useTime;

    /** 退款时间 */
    private LocalDateTime refundTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
