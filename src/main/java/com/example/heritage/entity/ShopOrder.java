package com.example.heritage.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@TableName("shop_order")
public class ShopOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long userId;
    private BigDecimal totalAmount;
    private BigDecimal payAmount;
    private Integer status;
    private String payType;
    private LocalDateTime payTime;
    private Long receiverAddressId;
    private String logisticsNo;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    
    // 订单商品明细（非数据库字段）
    @TableField(exist = false)
    private List<ShopOrderItem> orderItems;

    // 优惠券ID（非数据库字段，用于订单抵扣）
    @TableField(exist = false)
    private Long voucherId;
}