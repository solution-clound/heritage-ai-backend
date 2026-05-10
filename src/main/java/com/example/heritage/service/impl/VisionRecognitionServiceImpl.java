package com.example.heritage.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.example.heritage.dto.response.VisionRecognitionResponseDTO;
import com.example.heritage.service.VisionRecognitionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 视觉识别服务实现
 *
 * 直接调百炼平台 qwen-vl-plus 视觉理解模型
 * API文档: https://help.aliyun.com/zh/dashscope/developer-reference/dashscope-vl-plus
 */
@Slf4j
@Service
public class VisionRecognitionServiceImpl implements VisionRecognitionService {

    @Value("${langchain4j.open-ai.chat-model.base-url}")
    private String baseUrl;

    @Value("${langchain4j.open-ai.chat-model.api-key}")
    private String apiKey;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Override
    public VisionRecognitionResponseDTO recognize(String imageBase64, String userMessage) {
        log.info("开始视觉识别，baseUrl={}", baseUrl);

        try {
            String visionModelUrl = baseUrl + "/chat/completions";

            // 构建prompt
            String prompt = buildHeritagePrompt(userMessage);

            // 构建消息内容（多模态）
            List<Object> content = new ArrayList<>();

            // 图片对象
            Map<String, Object> imageItem = new HashMap<>();
            imageItem.put("type", "image_url");
            Map<String, String> imageUrlObj = new HashMap<>();
            imageUrlObj.put("url", "data:image/jpeg;base64," + imageBase64);
            imageItem.put("image_url", imageUrlObj);
            content.add(imageItem);

            // 文本对象
            Map<String, String> textItem = new HashMap<>();
            textItem.put("type", "text");
            textItem.put("text", prompt);
            content.add(textItem);

            // 消息
            Map<String, Object> message = new HashMap<>();
            message.put("role", "user");
            message.put("content", content);

            // 请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", "qwen-vl-plus");
            requestBody.put("messages", Collections.singletonList(message));
            requestBody.put("max_tokens", 800);

            String json = JSON.toJSONString(requestBody);
            log.info("视觉识别请求体大小: {} bytes", json.length());

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(visionModelUrl))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .timeout(java.time.Duration.ofSeconds(60))
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            int code = response.statusCode();
            String body = response.body();
            log.info("视觉识别响应: code={}, body={}", code, body);

            if (code != 200) {
                log.error("视觉识别API失败: code={}, body={}", code, body);
                return VisionRecognitionResponseDTO.builder()
                        .craftName("识别失败")
                        .description("API返回错误 " + code + "：" + body.substring(0, Math.min(200, body.length())))
                        .confidence(0.0)
                        .build();
            }

            return parseResponse(body);

        } catch (Exception e) {
            log.error("视觉识别失败：{}", e.getMessage(), e);
            return VisionRecognitionResponseDTO.builder()
                    .craftName("识别失败")
                    .description("图片识别过程中出现错误：" + e.getMessage())
                    .confidence(0.0)
                    .build();
        }
    }

    private String buildHeritagePrompt(String userMessage) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一个专业的非遗文化识别专家。请仔细分析这张图片中的工艺品。\n\n");
        sb.append("请从以下角度分析：\n");
        sb.append("1. 这是什么工艺品？（如：苏绣、青瓷、剪纸、漆器等）\n");
        sb.append("2. 来自哪个非遗项目或流派？\n");
        sb.append("3. 工艺特点和技法（如：双面绣、青釉、粉彩等）\n");
        sb.append("4. 产地或传承地区\n");
        sb.append("5. 简要介绍其历史和特色\n\n");
        if (userMessage != null && !userMessage.isBlank()) {
            sb.append("用户补充信息：").append(userMessage).append("\n\n");
        }
        sb.append("请用纯JSON格式返回，包含字段：heritageName（非遗项目名）、craftName（工艺品名）、");
        sb.append("features（工艺特点，用数组格式）、origin（产地/流派）、description（详细解说）、");
        sb.append("confidence（识别置信度0-1）。只返回JSON，不要其他内容。");
        return sb.toString();
    }

    private VisionRecognitionResponseDTO parseResponse(String response) {
        try {
            // 用fastjson2解析，精确提取 message.content
            JSONObject root = JSON.parseObject(response);
            JSONArray choices = root.getJSONArray("choices");
            if (choices == null || choices.isEmpty()) {
                log.error("响应中没有choices: {}", response);
                return VisionRecognitionResponseDTO.builder()
                        .craftName("解析失败")
                        .description("响应格式异常：无choices字段")
                        .confidence(0.0)
                        .build();
            }

            JSONObject firstChoice = choices.getJSONObject(0);
            JSONObject message = firstChoice.getJSONObject("message");
            if (message == null) {
                log.error("响应中没有message: {}", response);
                return VisionRecognitionResponseDTO.builder()
                        .craftName("解析失败")
                        .description("响应格式异常：无message字段")
                        .confidence(0.0)
                        .build();
            }

            String contentStr = message.getString("content");
            if (contentStr == null || contentStr.isBlank()) {
                log.error("响应中content为空: {}", response);
                return VisionRecognitionResponseDTO.builder()
                        .craftName("解析失败")
                        .description("响应内容为空")
                        .confidence(0.0)
                        .build();
            }

            // 去掉 ```json ... ``` 包裹
            contentStr = contentStr.trim();
            if (contentStr.startsWith("```json")) {
                contentStr = contentStr.substring(7);
            } else if (contentStr.startsWith("```")) {
                contentStr = contentStr.substring(3);
            }
            if (contentStr.endsWith("```")) {
                contentStr = contentStr.substring(0, contentStr.length() - 3);
            }
            contentStr = contentStr.trim();
            log.info("提取到的JSON content长度: {}", contentStr.length());

            // 解析content中的JSON
            JSONObject heritageResult = JSON.parseObject(contentStr);

            VisionRecognitionResponseDTO dto = new VisionRecognitionResponseDTO();
            dto.setHeritageName(getString(heritageResult, "heritageName"));
            dto.setCraftName(getString(heritageResult, "craftName"));
            dto.setFeatures(getFeaturesString(heritageResult, "features"));
            dto.setOrigin(getString(heritageResult, "origin"));
            dto.setDescription(getString(heritageResult, "description"));
            dto.setConfidence(getDouble(heritageResult, "confidence"));

            log.info("识别结果: heritageName={}, craftName={}, confidence={}",
                    dto.getHeritageName(), dto.getCraftName(), dto.getConfidence());

            return dto;

        } catch (Exception e) {
            log.error("解析视觉识别响应失败：{}，原始响应：{}", e.getMessage(), response);
            return VisionRecognitionResponseDTO.builder()
                    .craftName("解析失败")
                    .description("无法解析识别结果：" + e.getMessage())
                    .confidence(0.0)
                    .build();
        }
    }

    private String getString(JSONObject obj, String key) {
        Object val = obj.get(key);
        if (val == null) return "";
        return val.toString().trim();
    }

    private String getFeaturesString(JSONObject obj, String key) {
        Object val = obj.get(key);
        if (val == null) return "";
        if (val instanceof JSONArray) {
            JSONArray arr = (JSONArray) val;
            List<String> items = new ArrayList<>();
            for (Object item : arr) {
                if (item != null) items.add(item.toString().trim());
            }
            return String.join("、", items);
        }
        return val.toString();
    }

    private Double getDouble(JSONObject obj, String key) {
        Object val = obj.get(key);
        if (val == null) return 0.8;
        try {
            return Double.parseDouble(val.toString());
        } catch (NumberFormatException e) {
            return 0.8;
        }
    }
}
