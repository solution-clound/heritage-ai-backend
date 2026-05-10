package com.example.heritage.controller;

import com.example.heritage.ai.LangChain4jAssistantService;
import com.example.heritage.common.Result;
import com.example.heritage.dto.command.AiChatCommandDTO;
import com.example.heritage.dto.command.RoutePlanCommandDTO;
import com.example.heritage.dto.response.RoutePlanResponseDTO;
import com.example.heritage.dto.command.VisionRecognizeCommandDTO;
import com.example.heritage.dto.response.VisionRecognitionResponseDTO;
import com.example.heritage.entity.AiChatMessage;
import com.example.heritage.entity.AiChatSession;
import com.example.heritage.service.AiChatSessionService;
import com.example.heritage.service.RoutePlanService;
import com.example.heritage.service.VisionRecognitionService;
import com.example.heritage.util.JwtTokenUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/ai-chat")
@RequiredArgsConstructor
public class AiChatController {

    private final AiChatSessionService sessionService;
    private final LangChain4jAssistantService aiService;
    private final RoutePlanService routePlanService;
    private final VisionRecognitionService visionService;

    @PostMapping("/session/start")
    public Result<String> startSession(@RequestParam(required = false) String title) {
        Long userId = JwtTokenUtils.getCurrentUserId();
        String sessionId = sessionService.createSession(userId, title);
        return Result.success(sessionId);
    }

    @GetMapping("/session/current")
    public Result<String> getCurrentOrCreateSession() {
        Long userId = JwtTokenUtils.getCurrentUserId();
        String sessionId = sessionService.getCurrentOrCreateSession(userId);
        return Result.success(sessionId);
    }

    @GetMapping("/session/list")
    public Result<List<AiChatSession>> getSessionList() {
        Long userId = JwtTokenUtils.getCurrentUserId();
        List<AiChatSession> list = sessionService.getSessionList(userId);
        return Result.success(list);
    }

    @DeleteMapping("/session/{sessionId}")
    public Result<Void> deleteSession(@PathVariable String sessionId) {
        Long userId = JwtTokenUtils.getCurrentUserId();
        sessionService.deleteSession(sessionId, userId);
        return Result.success();
    }

    @PutMapping("/session/{sessionId}/title")
    public Result<Void> updateSessionTitle(@PathVariable String sessionId, @RequestParam String title) {
        sessionService.updateSessionTitle(sessionId, title);
        return Result.success();
    }

    @GetMapping("/session/{sessionId}/messages")
    public Result<List<AiChatMessage>> getSessionMessages(@PathVariable String sessionId) {
        List<AiChatMessage> messages = sessionService.getMessages(sessionId);
        return Result.success(messages);
    }

    @GetMapping(value = "/recommend", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> getRecommend() {
        Long userId = JwtTokenUtils.getCurrentUserId();
        if (userId == null) {
            return Flux.just("data: 请先登录\n\n");
        }

        String prompt = "请推荐3个适合的非遗项目。每个推荐包含：项目名称、简介、推荐理由。格式清晰美观。";

        return aiService.chatStream("recommend-" + userId, prompt, null, userId)
                .concatWith(Flux.just("[DONE]"))
                .doOnError(error -> {
                    log.error("AI推荐失败", error);
                }).onErrorResume(error ->
                        Flux.just("[ERROR]" + error.getMessage())
                );
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(@RequestBody AiChatCommandDTO dto) {
        Long userId = JwtTokenUtils.getCurrentUserId();

        if (userId != null && !sessionService.isSessionOwnedByUser(dto.getSessionId(), userId)) {
            return Flux.just("data: 无权访问此会话\n\n");
        }

        log.info("开始流式对话，sessionId: {}, userId: {}", dto.getSessionId(), userId);

        return aiService.chatStream(dto.getSessionId(), dto.getUserMessage(), dto.getCity(), userId)
                .concatWith(Flux.just("[DONE]"))
                .doOnError(error -> {
                    log.error("AI对话流失败", error);
                }).onErrorResume(error ->
                        Flux.just("[ERROR]" + error.getMessage())
                );
    }

    /**
     * 视觉识别非遗作品
     */
    @PostMapping("/recognize")
    public Result<VisionRecognitionResponseDTO> recognize(@RequestBody VisionRecognizeCommandDTO command) {
        log.info("视觉识别请求，userMessage={}", command.getUserMessage());
        VisionRecognitionResponseDTO result = visionService.recognize(
                command.getImageBase64(),
                command.getUserMessage()
        );
        return Result.success(result);
    }

    /**
     * 路线规划接口
     */
    @PostMapping("/route/plan")
    public Result<RoutePlanResponseDTO> planRoute(@RequestBody RoutePlanCommandDTO command) {
        try {
            if (!routePlanService.isRoutePlanningIntent(command.getUserMessage())) {
                String city = command.getCity();
                if (city == null || city.isEmpty()) {
                    city = routePlanService.extractCity(command.getUserMessage());
                }
                RoutePlanResponseDTO fallback = new RoutePlanResponseDTO();
                fallback.setCity(city);
                return Result.success(fallback);
            }

            String city = command.getCity();
            if (city == null || city.isEmpty()) {
                city = routePlanService.extractCity(command.getUserMessage());
            }
            command.setCity(city);

            log.info("路线规划请求: city={}, userMessage={}", city, command.getUserMessage());

            RoutePlanResponseDTO route = routePlanService.planRoute(command);
            return Result.success(route);
        } catch (Exception e) {
            log.error("路线规划失败", e);
            return Result.error("路线规划失败: " + e.getMessage());
        }
    }
}
