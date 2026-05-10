package com.example.heritage.service;

import com.example.heritage.dto.response.ShopOrderPayResponseDTO;

/**
 * 支付宝支付服务接口
 */
public interface AlipayService {

    /**
     * 调用支付宝预下单接口,生成支付链接/二维码
     *
     * @param orderId 订单ID
     * @param userId 用户ID
     * @return 支付响应(包含支付宝支付页面URL或二维码)
     */
    ShopOrderPayResponseDTO createPayment(Long orderId, Long userId);

    /**
     * 支付宝异步回调处理
     *
     * @param params 支付宝回调的POST参数
     * @return true=处理成功，false=处理失败
     */
    boolean handleNotify(java.util.Map<String, String> params);

    /**
     * 通过订单ID查询支付状态
     *
     * @param orderId 订单ID
     * @return true=已支付，false=未支付
     */
    boolean queryPaymentStatusByOrderId(Long orderId);
}
