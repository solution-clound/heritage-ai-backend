package com.example.heritage.dto.command;

import lombok.Data;

/**
 * 路线规划请求DTO
 */
@Data
public class RoutePlanCommandDTO {
    
    private String sessionId;
    
    /** 用户所在城市 */
    private String city;
    
    /** 用户消息（用于判断意图） */
    private String userMessage;
    
    /** 指定偏好类型，如"手工体验"、"观赏游览" */
    private String preferenceType;
}
