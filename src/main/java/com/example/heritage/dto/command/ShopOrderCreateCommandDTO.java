package com.example.heritage.dto.command;

import lombok.Data;

@Data
public class ShopOrderCreateCommandDTO {
    /** 商品ID */
    private String productId;
    
    /** 数量 */
    private Integer quantity;
    
    /** 收货地址ID */
    private Long addressId;
    
    /** 备注 */
    private String remark;
    
    /** 支付方式 */
    private String payType;

    /** 优惠券ID（选填） */
    private Long voucherId;
}
