package com.example.heritage.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShopOrderDetailResponseDTO {
    private Long id;
    private String orderNo;
    private BigDecimal totalAmount;
    private BigDecimal payAmount;
    private Integer status;
    private String statusDesc;
    private String payType;
    private LocalDateTime payTime;
    private String logisticsNo;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    
    // 收货地址
    private ReceiverAddressDTO receiverAddress;
    
    // 订单商品
    private List<OrderItemDTO> orderItems;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReceiverAddressDTO {
        private String receiver;
        private String phone;
        private String province;
        private String city;
        private String district;
        private String detail;
        private String fullAddress;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItemDTO {
        private Long id;
        private String productId;
        private String skuId;
        private String title;
        private String skuTitle;
        private BigDecimal price;
        private Integer quantity;
        private BigDecimal subtotal;
    }
}
