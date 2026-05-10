package com.example.heritage.dto.command;

import lombok.Data;

/**
 * 秒杀下单请求DTO
 */
@Data
public class VoucherOrderCreateCommandDTO {
    /** 优惠券ID */
    private Long voucherId;
}
