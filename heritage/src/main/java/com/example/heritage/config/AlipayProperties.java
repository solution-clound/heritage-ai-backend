package com.example.heritage.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 支付宝配置参数
 * 
 * 配置说明：
 * 1. app-id: 支付宝应用ID（从支付宝开放平台获取）
 * 2. private-key: 应用私钥（RSA2签名用）
 * 3. alipay-public-key: 支付宝公钥（用于验签）
 * 4. gateway: 支付宝网关（沙箱环境或正式环境）
 * 5. notify-url: 支付结果异步通知地址（必须是公网可访问的地址）
 * 
 * 获取方式：
 * 1. 登录支付宝开放平台 (https://open.alipay.com/)
 * 2. 创建应用 → 获取 App ID
 * 3. 开发设置 → 配置RSA2密钥 → 获取私钥和公钥
 * 4. 沙箱环境用于测试，正式环境需要审核
 */
@Data
@Component
@ConfigurationProperties(prefix = "alipay")
public class AlipayProperties {
    
    /** 支付宝应用ID */
    private String appId;
    
    /** 应用私钥（RSA2） */
    private String privateKey;
    
    /** 支付宝公钥 */
    private String alipayPublicKey;
    
    /** 支付宝网关 */
    private String gateway;
    
    /** 异步通知回调地址（支付完成后支付宝通知此地址） */
    private String notifyUrl;
    
    /** 是否使用沙箱环境 */
    private boolean sandbox = true;
}
