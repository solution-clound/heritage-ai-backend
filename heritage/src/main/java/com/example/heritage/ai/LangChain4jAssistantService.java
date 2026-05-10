package com.example.heritage.ai;

import com.example.heritage.service.AiChatSessionService;
import com.example.heritage.service.EmotionExtractorService;
import com.example.heritage.service.UserBehaviorService;
import com.example.heritage.service.VectorService;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

@Slf4j
@Service
public class LangChain4jAssistantService {

    @Autowired
    private HeritageAssistant heritageAssistant;
    @Autowired
    private AiChatSessionService sessionService;
    @Autowired
    private UserBehaviorService behaviorService;
    @Autowired
    private IntentRecognizer intentRecognizer;
    @Autowired
    private VectorService vectorService;
    @Autowired
    private EmotionExtractorService emotionExtractorService;
    @Autowired
    @Lazy
    private com.example.heritage.service.RoutePlanService routePlanService;
    @Autowired
    private EmbeddingModel embeddingModel;
    @Autowired
    private EmbeddingStore<TextSegment> embeddingStore;
    @Autowired
    private StringRedisTemplate redisTemplate;

    private final Random random = new Random();
    private static final double RAG_MIN_SCORE = 0.60;
    private static final int RAG_MAX_RESULTS = 3;
    private static final int RAG_MAX_CHARS = 800;

    @PostConstruct
    public void init() {
        log.info("LangChain4jAssistantService 初始化完成");
    }

    // ========== 核心路由方法 ==========

    public String chat(String sessionId, String userMessage, String city) {
        log.info("AI对话开始，sessionId: {}, userMessage: {}, city: {}", sessionId, userMessage, city);
        String extractedCity = intentRecognizer.extractCity(userMessage);
        String effectiveCity = (city != null && !city.isBlank()) ? city : extractedCity;
        String fullMessage = buildMessageWithContext(userMessage, effectiveCity);
        sessionService.saveMessage(sessionId, "user", userMessage);
        try {
            String response = heritageAssistant.chat(fullMessage);
            sessionService.saveMessage(sessionId, "assistant", response);
            log.info("AI对话完成，sessionId: {}, 响应长度: {}", sessionId, response.length());
            return response;
        } catch (Exception e) {
            log.error("AI对话失败，sessionId: {}", sessionId, e);
            throw new RuntimeException("AI对话失败: " + e.getMessage(), e);
        }
    }

    public String chat(String sessionId, String userMessage, String city, Long userId) {
        log.info("AI对话开始，sessionId: {}, userMessage: {}, city: {}, userId: {}", sessionId, userMessage, city, userId);
        String extractedCity = intentRecognizer.extractCity(userMessage);
        String effectiveCity = (city != null && !city.isBlank()) ? city : extractedCity;
        String fullMessage = buildFullMessage(userMessage, effectiveCity, userId, sessionId);
        sessionService.saveMessage(sessionId, "user", userMessage);
        try {
            String response = heritageAssistant.chat(fullMessage);
            sessionService.saveMessage(sessionId, "assistant", response);
            log.info("AI对话完成，sessionId: {}, 响应长度: {}", sessionId, response.length());
            return response;
        } catch (Exception e) {
            log.error("AI对话失败，sessionId: {}", sessionId, e);
            throw new RuntimeException("AI对话失败: " + e.getMessage(), e);
        }
    }

    public Flux<String> chatStream(String sessionId, String userMessage, String city) {
        log.info("开始AI流式对话，sessionId: {}, city: {}", sessionId, city);
        String extractedCity = intentRecognizer.extractCity(userMessage);
        String effectiveCity = (city != null && !city.isBlank()) ? city : extractedCity;
        String fullMessage = buildMessageWithContext(userMessage, effectiveCity);
        sessionService.saveMessage(sessionId, "user", userMessage);
        return chatStreamWithRetry(sessionId, fullMessage, null, null);
    }

    public Flux<String> chatStream(String sessionId, String userMessage, String city, Long userId) {
        log.info("开始AI流式对话，sessionId: {}, city: {}, userId: {}", sessionId, city, userId);
        String extractedCity = intentRecognizer.extractCity(userMessage);
        String effectiveCity = (city != null && !city.isBlank()) ? city : extractedCity;
        String fullMessage = buildFullMessage(userMessage, effectiveCity, userId, sessionId);
        sessionService.saveMessage(sessionId, "user", userMessage);
        return chatStreamWithRetry(sessionId, fullMessage, userId, userMessage);
    }

    private Flux<String> chatStreamWithRetry(String sessionId, String fullMessage,
                                               Long userId, String userMessage) {
        log.info("chatStreamWithRetry 开始，sessionId: {}, fullMessage长度: {}", sessionId, fullMessage.length());
        StringBuilder fullResponse = new StringBuilder();
        String savedSessionId = sessionId;
        Long savedUserId = userId;
        String savedUserMessage = userMessage;

        Flux<String> welcomeFlux = Flux.empty();
        try {
            var msgs = sessionService.getMessages(sessionId);
            boolean isFirst = msgs == null || msgs.isEmpty();
            if (isFirst) {
                welcomeFlux = Flux.just("\uD83D\uDC4B 您好！我是文旅智能助手，可以为您提供以下服务：\n\n\uD83C\uDFDE 《景点导览》：介绍各类文化遗产景点\n\uD83D\uDCC5 《行程规划》：根据您的兴趣推荐路线\n\uD83C\uDFAB 《票务查询》：查看景区门票信息\n\uD83C\uDF7C 《美食推荐》：介绍当地特色美食\n\uD83C\uDFE8 《住宿建议》：推荐周边优质酒店\n\n请选择您感兴趣的服务，开始对话吧！");
                log.info("首次对话，自动添加欢迎语");
            }
        } catch (Exception e) {
            log.warn("检查会话历史失败: {}", e.getMessage());
        }

        return Flux.concat(welcomeFlux, heritageAssistant.chatStream(fullMessage)
                .retry(3)
                .doOnNext(chunk -> fullResponse.append(chunk))
                .doOnComplete(() -> {
                    String response = fullResponse.toString();
                    log.info("AI流式对话完成，sessionId: {}, 响应长度: {}", savedSessionId, response.length());
                    try {
                        sessionService.saveMessage(savedSessionId, "assistant", response);
                    } catch (Exception e) {
                        log.error("保存AI回复失败: {}", e.getMessage(), e);
                    }
                    if (savedUserId != null && savedUserMessage != null) {
                        emotionExtractorService.extractAndStore(savedUserId, savedSessionId, savedUserMessage, response);
                    }
                })
                .doOnError(e -> {
                    log.error("AI流式对话最终失败，sessionId: {}", sessionId, e);
                }));
    }

    // ========== RAG 手动检索 ==========

    private String queryRagStore(String userMessage) {
        log.info("【RAG手动检索】=== 开始 === query={}", userMessage);
        if (embeddingStore == null) {
            log.error("【RAG手动检索】embeddingStore 为 NULL！bean未创建");
            return null;
        }
        if (embeddingModel == null) {
            log.error("【RAG手动检索】embeddingModel 为 NULL！");
            return null;
        }
        log.info("【RAG手动检索】embeddingStore类型: {}", embeddingStore.getClass().getName());
        try {
            Embedding queryEmbedding = embeddingModel.embed(userMessage).content();
            log.info("【RAG手动检索】向量化完成，维度: {}", queryEmbedding.dimension());
            EmbeddingSearchResult<TextSegment> result = embeddingStore.search(
                    EmbeddingSearchRequest.builder()
                            .queryEmbedding(queryEmbedding)
                            .maxResults(10)
                            .build());
            log.info("【RAG手动检索】检索到 {} 条原始结果", result.matches().size());

            List<String> fragments = new ArrayList<>();
            int idx = 1;
            for (EmbeddingMatch<TextSegment> match : result.matches()) {
                log.info("【RAG手动检索】  匹配{}: score={}, text={}",
                        idx, String.format("%.4f", match.score()),
                        match.embedded().text().substring(0, Math.min(50, match.embedded().text().length())));
                if (match.score() < RAG_MIN_SCORE) continue;
                String text = match.embedded().text();
                if (text.length() > RAG_MAX_CHARS) {
                    text = text.substring(0, RAG_MAX_CHARS) + "...(已截断)";
                }
                fragments.add("[知识片段" + idx + "] " + text);
                if (fragments.size() >= RAG_MAX_RESULTS) break;
                idx++;
            }
            log.info("【RAG手动检索】=== 完成 === 过滤后{}条", fragments.size());
            if (fragments.isEmpty()) return null;
            return String.join("\n\n", fragments);
        } catch (Exception e) {
            log.error("【RAG手动检索】异常: {}", e.getMessage(), e);
            return null;
        }
    }

    // ========== 构建消息上下文 ==========

    private String buildMessageWithContext(String userMessage, String city) {
        log.info("buildMessageWithContext 被调用，userMessage: {}, city: {}", userMessage, city);
        StringBuilder sb = new StringBuilder();

        if (city != null && !city.isBlank()) {
            sb.append("【用户位置：").append(city).append("】\n");
        }
        sb.append(userMessage);
        return sb.toString();
    }

    private String buildFullMessage(String userMessage, String city, Long userId, String sessionId) {
        StringBuilder sb = new StringBuilder();

        // 1. 从 Redis 读取情感提取服务存储的偏好
        if (userId != null) {
            try {
                Map<Object, Object> redisPrefs = redisTemplate.opsForHash().entries("preference:user:" + userId);
                if (redisPrefs != null && !redisPrefs.isEmpty()) {
                    sb.append("【用户偏好参考】（来自历史对话）\n");
                    Object likes = redisPrefs.get("heritageLikes");
                    if (likes != null && !likes.toString().equals("[]")) {
                        sb.append("- 喜欢的非遗类型：").append(likes).append("\n");
                    }
                    Object travel = redisPrefs.get("travelNeeds");
                    if (travel != null && !travel.toString().equals("[]")) {
                        sb.append("- 出行需求：").append(travel).append("\n");
                    }
                    Object time = redisPrefs.get("preferredTime");
                    if (time != null) {
                        sb.append("- 偏好时段：").append(time).append("\n");
                    }
                    Object budget = redisPrefs.get("budget");
                    if (budget != null) {
                        sb.append("- 预算偏好：").append(budget).append("\n");
                    }
                    sb.append("\n");
                }
            } catch (Exception e) {
                log.warn("读取Redis偏好失败：{}", e.getMessage());
            }

            // 2. 从 MySQL 读取行为分析偏好
            try {
                Map<String, Object> preference = behaviorService.analyzePreferences(userId);
                if (preference != null && !preference.isEmpty()) {
                    sb.append("【用户行为偏好】（来自浏览记录）\n");
                    if (preference.get("heritageType") != null) {
                        sb.append("- 喜欢的非遗类型：").append(preference.get("heritageType")).append("\n");
                    }
                    if (preference.get("favoriteSkill") != null) {
                        sb.append("- 喜欢的技艺：").append(preference.get("favoriteSkill")).append("\n");
                    }
                    if (preference.get("venue") != null) {
                        sb.append("- 喜欢的场馆：").append(preference.get("venue")).append("\n");
                    }
                    sb.append("\n");
                }
            } catch (Exception e) {
                log.warn("获取用户偏好失败：{}", e.getMessage());
            }
        }

        try {
            // 路径规划优先
            if (routePlanService.isRoutePlanningIntent(userMessage)) {
                try {
                    log.info("检测到路径规划意图，正在调用 RoutePlanService...");
                    var routePlanDTO = new com.example.heritage.dto.command.RoutePlanCommandDTO();
                    routePlanDTO.setCity(city);
                    routePlanDTO.setPreferenceType(null);
                    var routeResult = routePlanService.planRoute(routePlanDTO);
                    if (routeResult != null && routeResult.getTheme() != null) {
                        sb.append("【路线规划结果】\n");
                        sb.append("主题：").append(routeResult.getTheme()).append("\n");
                        if (routeResult.getVenues() != null) {
                            for (var venue : routeResult.getVenues()) {
                                sb.append("\n第").append(venue.getOrder()).append("站：").append(venue.getName()).append("\n");
                                sb.append("   地址：").append(venue.getAddress() != null ? venue.getAddress() : "待查询").append("\n");
                                sb.append("   体验：").append(venue.getExperience() != null ? venue.getExperience() : "").append("\n");
                                sb.append("   建议时长：").append(venue.getDuration() != null ? venue.getDuration() : "").append("\n");
                                if (venue.getTransportation() != null && !venue.getTransportation().isBlank()) {
                                    sb.append("   交通：").append(venue.getTransportation()).append("\n");
                                }
                            }
                        }
                        if (routeResult.getTips() != null && !routeResult.getTips().isEmpty()) {
                            sb.append("\n温馨提示：");
                            for (String tip : routeResult.getTips()) {
                                sb.append(" ").append(tip);
                            }
                            sb.append("\n");
                        }
                        sb.append("\n");
                        log.info("路线规划成功，主题：{}", routeResult.getTheme());
                    }
                } catch (Exception routeEx) {
                    log.warn("RoutePlanService 调用失败: {}", routeEx.getMessage());
                }
            }

            // 手动注入 RAG 知识库检索结果
            String ragContext = queryRagStore(userMessage);
            if (ragContext != null && !ragContext.isBlank()) {
                sb.append("【RAG知识库检索结果】（以下信息来自非遗知识库PDF，请优先参考并引用标注）\n");
                sb.append(ragContext).append("\n\n");
            }
        } catch (Exception e) {
            log.warn("上下文构建异常: {}", e.getMessage());
        }

        if (city != null && !city.isBlank()) {
            try {
                String vectorContext = vectorService.semanticSearch(city + " " + userMessage, null);
                if (vectorContext != null && !vectorContext.isBlank()) {
                    sb.append("【向量知识库上下文】\n").append(vectorContext).append("\n\n");
                }
            } catch (Exception e) {
                log.warn("VectorStore 查询失败：{}", e.getMessage());
            }
        }

        if (city != null && !city.isBlank()) {
            sb.append("【用户位置：").append(city).append("】\n");
        }
        sb.append(userMessage);
        return sb.toString();
    }

    // ========== 保留原有用法（兼容）==========

    public String chat(String userMessage) {
        return heritageAssistant.chat(userMessage);
    }

    public String chat(String sessionId, String userMessage) {
        sessionService.saveMessage(sessionId, "user", userMessage);
        try {
            String response = heritageAssistant.chat(userMessage);
            sessionService.saveMessage(sessionId, "assistant", response);
            return response;
        } catch (Exception e) {
            log.error("AI对话失败，sessionId: {}", sessionId, e);
            throw new RuntimeException("AI对话失败: " + e.getMessage(), e);
        }
    }

    public Flux<String> chatStream(String sessionId, String userMessage) {
        sessionService.saveMessage(sessionId, "user", userMessage);
        return heritageAssistant.chatStream(userMessage)
                .doOnComplete(() -> log.info("AI流式对话完成，sessionId: {}", sessionId))
                .doOnError(e -> log.error("AI流式对话失败，sessionId: {}", sessionId, e));
    }

    public String chatForRoute(String prompt) {
        log.info("生成路线，prompt: {}", prompt);
        try {
            String response = heritageAssistant.chat(prompt);
            log.info("路线生成完成，响应长度: {}", response.length());
            return response;
        } catch (Exception e) {
            log.error("路线生成失败", e);
            throw new RuntimeException("路线生成失败: " + e.getMessage(), e);
        }
    }
}
