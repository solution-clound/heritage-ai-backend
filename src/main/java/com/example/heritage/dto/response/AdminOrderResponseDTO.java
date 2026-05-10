package com.example.heritage.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理员订单列表返回DTO（包含订单商品明细和状态文本）
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AdminOrderResponseDTO {
    private Long id;
    private String orderNo;
    private Long userId;
    private BigDecimal totalAmount;
    private BigDecimal payAmount;
    private Integer status;
    private String statusText;
    private String payType;
    private String payTypeName;
    private String logisticsNo;
    private LocalDateTime payTime;
    private Long receiverAddressId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private List<OrderItemDTO> items;
    private AddressDTO receiverAddress;
    private String mainProductTitle;
    private Integer itemCount;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    @Builder
    public static class OrderItemDTO {
        private Long id;
        private Long orderId;
        private String productId;
        private String skuId;
        private String title;
        private String skuTitle;
        private BigDecimal price;
        private Integer quantity;
        private BigDecimal subtotal;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    @Builder
    public static class AddressDTO {
        private Long id;
        private Long userId;
        private String receiver;
        private String phone;
        private String province;
        private String city;
        private String district;
        private String detail;
        private String fullAddress;
        private Integer isDefault;
    }
}
