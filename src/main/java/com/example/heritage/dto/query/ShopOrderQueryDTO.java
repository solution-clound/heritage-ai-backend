package com.example.heritage.dto.query;

import lombok.Data;

@Data
public class ShopOrderQueryDTO {
    private Integer page = 1;
    private Integer pageSize = 10;
    private Integer status; // 订单状态筛选
}
