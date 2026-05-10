package com.example.heritage.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alipay.api.AlipayApiException;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.internal.util.AlipaySignature;
import com.alipay.api.request.AlipayTradePrecreateRequest;
import com.alipay.api.request.AlipayTradeQueryRequest;
import com.alipay.api.response.AlipayTradePrecreateResponse;
import com.alipay.api.response.AlipayTradeQueryResponse;
import com.example.heritage.config.AlipayProperties;
import com.example.heritage.dto.response.ShopOrderPayResponseDTO;
import com.example.heritage.entity.ShopOrder;
import com.example.heritage.enums.OrderStatus;
import com.example.heritage.exception.BusinessException;
import com.example.heritage.mapper.ShopOrderMapper;
import com.example.heritage.service.AlipayService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
public class AlipayServiceImpl implements AlipayService {

    private final AlipayProperties alipayProperties;
    private final ShopOrderMapper shopOrderMapper;
    private final DefaultAlipayClient alipayClient;

    public AlipayServiceImpl(AlipayProperties alipayProperties,
                            ShopOrderMapper shopOrderMapper) {
        this.alipayProperties = alipayProperties;
        this.shopOrderMapper = shopOrderMapper;

        String gateway = alipayProperties.isSandbox()
                ? "https://openapi-sandbox.dl.alipaydev.com/gateway.do"
                : alipayProperties.getGateway();

        this.alipayClient = new DefaultAlipayClient(
                gateway,
                alipayProperties.getAppId(),
                alipayProperties.getPrivateKey(),
                "json",
                "UTF-8",
                alipayProperties.getAlipayPublicKey(),
                "RSA2"
        );
        log.info("支付宝客户端初始化完成，沙箱={}，网关={}", alipayProperties.isSandbox(), gateway);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopOrderPayResponseDTO createPayment(Long orderId, Long userId) {
        ShopOrder order = shopOrderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException("无权操作该订单");
        }
        if (!OrderStatus.PENDING.getCode().equals(order.getStatus())) {
            throw new BusinessException("当前状态不允许支付");
        }

        // =========================================================
        // 方案A：沙箱模拟支付（直接标记已支付，不需要扫码）
        // =========================================================
        order.setStatus(OrderStatus.PAID.getCode());
        order.setPayTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        order.setPayType("ALI");
        shopOrderMapper.updateById(order);
        log.info("沙箱模拟支付成功，订单号：{}", order.getOrderNo());

        return ShopOrderPayResponseDTO.builder()
                .orderId(orderId)
                .outTradeNo(order.getOrderNo())
                .totalAmount(order.getPayAmount().toString())
                .build();

        // =========================================================
        // 方案B：真实沙箱支付（生成二维码，用沙箱APP扫码）
        // 如需启用，删除上方方案A全部代码，取消下方注释
        // =========================================================
        // String subject = "Heritage商城-" + order.getOrderNo();
        // String totalAmountStr = order.getPayAmount().toString();
        // String outTradeNo = order.getOrderNo();
        //
        // try {
        //     AlipayTradePrecreateRequest request = new AlipayTradePrecreateRequest();
        //     Map<String, Object> bizContent = new HashMap<>();
        //     bizContent.put("out_trade_no", outTradeNo);
        //     bizContent.put("total_amount", totalAmountStr);
        //     bizContent.put("subject", subject);
        //     bizContent.put("timeout_express", "30m");
        //     request.setBizContent(JSON.toJSONString(bizContent));
        //     request.setNotifyUrl(alipayProperties.getNotifyUrl());
        //
        //     AlipayTradePrecreateResponse response = alipayClient.execute(request);
        //
        //     if (!response.isSuccess()) {
        //         log.error("支付宝预下单失败：{}", response.getMsg());
        //         throw new BusinessException("支付下单失败：" + response.getMsg());
        //     }
        //
        //     log.info("支付宝预下单成功，订单号={}，二维码={}", outTradeNo, response.getQrCode());
        //
        //     return ShopOrderPayResponseDTO.builder()
        //             .orderId(orderId)
        //             .outTradeNo(outTradeNo)
        //             .qrCode(response.getQrCode())
        //             .totalAmount(totalAmountStr)
        //             .build();
        //
        // } catch (AlipayApiException e) {
        //     log.error("支付宝API调用异常：{}", e.getMessage());
        //     throw new BusinessException("支付请求失败：" + e.getMessage());
        // }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean handleNotify(Map<String, String> params) {
        try {
            boolean signVerified = AlipaySignature.rsaCheckV1(
                    params,
                    alipayProperties.getAlipayPublicKey(),
                    "UTF-8",
                    "RSA2"
            );

            if (!signVerified) {
                log.error("支付宝回调验签失败");
                return false;
            }

            String outTradeNo = params.get("out_trade_no");
            String tradeNo = params.get("trade_no");
            String tradeStatus = params.get("trade_status");

            log.info("支付宝异步通知：商户订单号={}，支付宝交易号={}，交易状态={}",
                    outTradeNo, tradeNo, tradeStatus);

            if ("TRADE_SUCCESS".equals(tradeStatus) || "TRADE_FINISHED".equals(tradeStatus)) {
                ShopOrder order = shopOrderMapper.selectOne(
                        new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ShopOrder>()
                                .eq(ShopOrder::getOrderNo, outTradeNo)
                );
                if (order != null && OrderStatus.PENDING.getCode().equals(order.getStatus())) {
                    order.setStatus(OrderStatus.PAID.getCode());
                    order.setPayTime(LocalDateTime.now());
                    order.setUpdateTime(LocalDateTime.now());
                    shopOrderMapper.updateById(order);
                    log.info("订单支付状态更新成功：{}", outTradeNo);
                }
            }

            return true;
        } catch (AlipayApiException e) {
            log.error("支付宝回调处理异常：{}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean queryPaymentStatusByOrderId(Long orderId) {
        ShopOrder order = shopOrderMapper.selectById(orderId);
        if (order == null) {
            return false;
        }
        if (!OrderStatus.PENDING.getCode().equals(order.getStatus())) {
            return true;
        }
        return queryPaymentStatus(order.getOrderNo());
    }

    public boolean queryPaymentStatus(String outTradeNo) {
        try {
            AlipayTradeQueryRequest request = new AlipayTradeQueryRequest();
            Map<String, Object> bizContent = new HashMap<>();
            bizContent.put("out_trade_no", outTradeNo);
            request.setBizContent(JSON.toJSONString(bizContent));

            AlipayTradeQueryResponse response = alipayClient.execute(request);

            if (response.isSuccess()) {
                String status = response.getTradeStatus();
                log.info("查询支付状态，订单号={}，状态={}", outTradeNo, status);
                return "TRADE_SUCCESS".equals(status) || "TRADE_FINISHED".equals(status);
            }
            log.warn("查询支付状态失败：{}", response.getMsg());
        } catch (AlipayApiException e) {
            log.error("查询支付状态异常：{}", e.getMessage());
        }
        return false;
    }
}
