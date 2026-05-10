package com.example.heritage.service;

import com.example.heritage.dto.response.VisionRecognitionResponseDTO;

/**
 * 视觉识别服务接口
 */
public interface VisionRecognitionService {

    /**
     * 识别非遗作品图片
     *
     * @param imageBase64 图片Base64编码
     * @param userMessage 用户附带的文字描述（可选）
     * @return 识别结果
     */
    VisionRecognitionResponseDTO recognize(String imageBase64, String userMessage);
}
