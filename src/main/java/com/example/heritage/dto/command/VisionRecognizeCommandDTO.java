package com.example.heritage.dto.command;

import lombok.Data;

/**
 * 视觉识别请求DTO
 */
@Data
public class VisionRecognizeCommandDTO {
    /** 图片Base64编码（不含data:image前缀） */
    private String imageBase64;
    /** 用户附带的文字描述 */
    private String userMessage;
}
