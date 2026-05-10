package com.example.heritage.dto.command;

import lombok.Data;

/**
 * AI聊天请求DTO
 */
@Data
public class AiChatCommandDTO {

    private String sessionId;

    /** 用户消息 */
    private String userMessage;

    /** 用户城市 */
    private String city;

    /** 偏好非遗类型 */
    private String heritageType;

    /** 偏好技艺 */
    private String favoriteSkill;

    /** 偏好场馆 */
    private String venue;
}
