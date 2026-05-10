package com.example.heritage.config;

import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class AlipayConfig {
    
    private final AlipayProperties alipayProperties;
    private AlipayClient alipayClient;
    
    public AlipayConfig(AlipayProperties alipayProperties) {
        this.alipayProperties = alipayProperties;
        initAlipayClient();
    }
    
    private void initAlipayClient() {
        try {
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
            
            log.info("支付宝客户端初始化成功，沙箱={}，网关={}", alipayProperties.isSandbox(), gateway);
        } catch (Exception e) {
            log.warn("支付宝客户端初始化失败，支付功能将不可用：{}", e.getMessage());
            this.alipayClient = null;
        }
    }
    
    public AlipayClient getAlipayClient() {
        return alipayClient;
    }
    
    public boolean isAvailable() {
        return alipayClient != null;
    }
}
