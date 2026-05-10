package com.example.heritage.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShopOrderPayResponseDTO {
    /** 订单ID */
    private Long orderId;
    /** 支付宝交易号 */
    private String tradeNo;
    /** 商户订单号 */
    private String outTradeNo;
    /** 调起支付的二维码/链接 */
    private String qrCode;
    /** 支付页面URL（用于网页支付） */
    private String payUrl;
    /** 总金额 */
    private String totalAmount;
}
