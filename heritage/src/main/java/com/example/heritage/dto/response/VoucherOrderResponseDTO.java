package com.example.heritage.dto.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class VoucherOrderResponseDTO {

    private Long id;
    private Long voucherId;
    private String voucherTitle;
    private Long shopId;
    private String shopName;
    private Integer status;           // 1=待支付 2=已支付 3=已核销 4=已取消 5=退款中 6=已退款
    private String statusName;
    private BigDecimal payValue;      // 购买金额
    private BigDecimal actualValue;   // 抵扣金额
    private Integer discountType;     // 1=满减 2=折扣
    private LocalDateTime createTime;
    private LocalDateTime payTime;
    private LocalDateTime useTime;
}
