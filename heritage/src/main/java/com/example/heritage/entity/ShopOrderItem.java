package com.example.heritage.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("shop_order_item")
public class ShopOrderItem {
    @TableId(type = IdType.AUTO)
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