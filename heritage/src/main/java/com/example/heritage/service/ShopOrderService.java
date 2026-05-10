package com.example.heritage.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.dto.command.ShopOrderCreateCommandDTO;
import com.example.heritage.dto.query.ShopOrderQueryDTO;
import com.example.heritage.dto.response.ShopOrderDetailResponseDTO;
import com.example.heritage.dto.response.ShopOrderListResponseDTO;

import java.util.List;

public interface ShopOrderService {

    /**
     * 创建订单
     * @param command 创建订单DTO
     * @param userId 当前用户ID
     * @return 订单详情
     */
    ShopOrderDetailResponseDTO createOrder(ShopOrderCreateCommandDTO command, Long userId);

    /**
     * 分页查询用户订单列表
     * @param queryDTO 查询条件
     * @param userId 当前用户ID
     * @return 分页订单列表
     */
    Page<ShopOrderListResponseDTO> getOrderPage(ShopOrderQueryDTO queryDTO, Long userId);

    /**
     * 获取订单详情
     * @param orderId 订单ID
     * @param userId 当前用户ID
     * @return 订单详情
     */
    ShopOrderDetailResponseDTO getOrderDetail(Long orderId, Long userId);

    /**
     * 取消订单
     * @param orderId 订单ID
     * @param userId 当前用户ID
     */
    void cancelOrder(Long orderId, Long userId);

    /**
     * 确认收货
     * @param orderId 订单ID
     * @param userId 当前用户ID
     */
    void confirmReceipt(Long orderId, Long userId);

    /**
     * 支付订单
     * @param orderId 订单ID
     * @param userId 当前用户ID
     */
    void payOrder(Long orderId, Long userId);

    /**
     * 获取用户订单数量（各状态）
     * @param userId 用户ID
     * @return 各状态订单数量
     */
    List<ShopOrderCountDTO> getOrderCountByStatus(Long userId);

    /**
     * 订单统计DTO
     */
    class ShopOrderCountDTO {
        private Integer status;
        private Long count;
        public Integer getStatus() { return status; }
        public void setStatus(Integer status) { this.status = status; }
        public Long getCount() { return count; }
        public void setCount(Long count) { this.count = count; }
    }
}
