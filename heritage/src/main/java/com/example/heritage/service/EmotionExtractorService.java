package com.example.heritage.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 用户情感与偏好提取服务
 *
 * 工作流程：
 * 1. 每次用户发消息后，从对话历史中提取情感标签和偏好
 * 2. 存入 Redis（TTL 1天），打通会话记忆与主动推送
 * 3. ProactivePushService 读取 Redis 队列，生成个性化推送
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmotionExtractorService {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    // ========== Redis Key 常量 ==========
    private static final String EMOTION_KEY       = "emotion:user:";
    private static final String PREFERENCE_KEY    = "preference:user:";
    private static final String PUSH_QUEUE_KEY    = "push:queue:user:";
    private static final String EXTRACT_FLAG_KEY  = "emotion:extract:session:";

    // TTL：1天
    private static final Duration TTL = Duration.ofDays(30);

    // ========== 对话后提取（核心方法）==========
    /**
     * 从对话历史中提取用户情感与偏好，存入 Redis
     *
     * @param userId      用户ID
     * @param sessionId   会话ID
     * @param userMessage 最新用户消息
     * @param aiResponse  AI 回复（含情绪建议）
     */
    public void extractAndStore(Long userId, String sessionId,
                                 String userMessage, String aiResponse) {
        if (userId == null) return;
        try {
            // 1. 从 Redis 读取已有偏好
            Map<Object, Object> rawPrefs = redisTemplate.opsForHash().entries(PREFERENCE_KEY + userId);
            Map<String, Object> allInterests = new HashMap<>();
            for (Map.Entry<Object, Object> e : rawPrefs.entrySet()) {
                allInterests.put(String.valueOf(e.getKey()), e.getValue());
            }

            // 2. 从用户消息中提取偏好
            extractInterestsFromMessage(userMessage, allInterests);

            // 3. 推断当前情绪（基于消息语气+AI回复建议）
            String emotion = inferEmotion(userMessage, aiResponse);

            // 4. 更新 Redis
            storeEmotion(userId, emotion);
            storePreferences(userId, allInterests);
            updateActiveStatus(userId);

            // 5. 标记已做过提取，避免同一会话重复提取
            redisTemplate.opsForValue().set(EXTRACT_FLAG_KEY + sessionId, "1", Duration.ofHours(2));

            log.info("【情感提取】userId={}, emotion={}, interests={}, sessionId={}",
                    userId, emotion, allInterests, sessionId);
        } catch (Exception e) {
            log.warn("【情感提取】失败 userId={}: {}", userId, e.getMessage());
        }
    }

    // ========== 偏好提取（关键词匹配）==========
    private void extractInterestsFromMessage(String message, Map<String, Object> prefs) {
        if (message == null || message.isBlank()) return;
        String lower = message.toLowerCase();

        // --- 兴趣（非遗类型/技艺）---
        String[] heritageKeywords = {
                "粤剧", "京剧", "昆曲", "皮影", "剪纸", "苏绣", "蜀绣",
                "风筝", "瓷器", "紫砂", "针灸", "武术", "中医", "书法",
                "国画", "陶瓷", "漆器", "木雕", "竹编", "扎染", "香道",
                "茶艺", "香云纱", "广彩", "潮绣", "瑶绣", "灰塑", "砖雕",
                "舞狮", "醒狮", "舞貔貅", "舞春牛", "舞龙", "龙舟", "扒龙舟",
                "舞师", "舞虱",  // 同音容错：用户可能输入错别字
                "广绣", "古琴", "琵琶", "二胡", "相声", "评书", "变脸",
                "年画", "泥塑", "面塑", "糖画", "刺绣", "蜡染", "景泰蓝"
        };
        Set<String> heritageLikes = loadStringSet(prefs, "heritageLikes");
        for (String kw : heritageKeywords) {
            if (lower.contains(kw)) heritageLikes.add(kw);
        }
        if (!heritageLikes.isEmpty()) prefs.put("heritageLikes", new ArrayList<>(heritageLikes));

        // --- 出行需求 ---
        Set<String> travelNeeds = loadStringSet(prefs, "travelNeeds");
        if (lower.contains("带孩子") || lower.contains("带小孩") || lower.contains("亲子"))
            travelNeeds.add("亲子");
        if (lower.contains("周末") || lower.contains("双休") || lower.contains("周六") || lower.contains("周日"))
            travelNeeds.add("周末出行");
        if (lower.contains("假期") || lower.contains("长假") || lower.contains("五一") || lower.contains("国庆"))
            travelNeeds.add("假期出行");
        if (lower.contains("一天") || lower.contains("一日游") || lower.contains("当天"))
            travelNeeds.add("一日游");
        if (lower.contains("两天") || lower.contains("两日") || lower.contains("过夜"))
            travelNeeds.add("过夜游");
        if (lower.contains("团建") || lower.contains("公司") || lower.contains("团"))
            travelNeeds.add("团建");
        if (lower.contains("情侣") || lower.contains("约会") || lower.contains("二人"))
            travelNeeds.add("情侣");
        if (lower.contains("老人") || lower.contains("父母") || lower.contains("长辈"))
            travelNeeds.add("家庭");
        if (!travelNeeds.isEmpty()) prefs.put("travelNeeds", new ArrayList<>(travelNeeds));

        // --- 带孩子标志 ---
        if (lower.contains("带孩子") || lower.contains("带小孩") || lower.contains("小朋友")) {
            prefs.put("withKids", "true");
        }

        // --- 偏好时段 ---
        if (lower.contains("早上") || lower.contains("上午") || lower.contains("中午"))
            prefs.put("preferredTime", "上午");
        if (lower.contains("下午") || lower.contains("傍晚"))
            prefs.put("preferredTime", "下午");
        if (lower.contains("晚上") || lower.contains("夜间"))
            prefs.put("preferredTime", "晚上");

        // --- 预算 ---
        if (lower.contains("免费") || lower.contains("不花钱"))
            prefs.put("budget", "免费");
        else if (lower.contains("便宜") || lower.contains("实惠") || lower.contains("划算"))
            prefs.put("budget", "实惠");
        else if (lower.contains("高端") || lower.contains("品质") || lower.contains("精品"))
            prefs.put("budget", "品质");

        // --- 位置偏好 ---
        if (lower.contains("近") || lower.contains("附近") || lower.contains("本地"))
            prefs.put("locationScope", "附近");
        if (lower.contains("远") || lower.contains("外地") || lower.contains("跨城"))
            prefs.put("locationScope", "远处");

        prefs.put("extractedAt", LocalDateTime.now().toString());
    }

    // ========== 情绪推断（基于语气）==========
    private String inferEmotion(String userMessage, String aiResponse) {
        if (userMessage == null) return "未知";
        String lower = userMessage.toLowerCase();

        // 明确表达情绪的词
        if (lower.contains("开心") || lower.contains("高兴") || lower.contains("太好了")
                || lower.contains("好期待") || lower.contains("喜欢"))
            return "愉悦";
        if (lower.contains("好奇") || lower.contains("想知道") || lower.contains("想了解")
                || lower.contains("为什么") || lower.contains("怎么回事"))
            return "好奇";
        if (lower.contains("压力大") || lower.contains("累") || lower.contains("焦虑")
                || lower.contains("烦恼") || lower.contains("郁闷"))
            return "压力";
        if (lower.contains("无聊") || lower.contains("没事干") || lower.contains("闲着"))
            return "无聊";
        if (lower.contains("生气") || lower.contains("讨厌") || lower.contains("烦人")
                || lower.contains("真烦"))
            return "烦躁";
        if (lower.contains("感动") || lower.contains("震撼") || lower.contains("惊叹")
                || lower.contains("厉害"))
            return "惊叹";

        // AI 回复中包含的情绪建议
        if (aiResponse != null) {
            String aiLower = aiResponse.toLowerCase();
            if (aiLower.contains("愉悦") || aiLower.contains("开心") || aiLower.contains("轻松"))
                return "愉悦";
            if (aiLower.contains("好奇") || aiLower.contains("求知") || aiLower.contains("兴趣"))
                return "好奇";
            if (aiLower.contains("平静") || aiLower.contains("放松") || aiLower.contains("舒缓"))
                return "平静";
        }

        return "平静";
    }

    // ========== 存储 ==========
    private void storeEmotion(Long userId, String emotion) {
        String key = EMOTION_KEY + userId;
        Map<String, String> map = new HashMap<>();
        map.put("emotion", emotion);
        map.put("updatedAt", LocalDateTime.now().toString());

        // 追加到最近历史（最多保留3条）
        try {
            String historyStr = redisTemplate.opsForHash().get(key, "recentEmotions") == null
                    ? "[]" : (String) redisTemplate.opsForHash().get(key, "recentEmotions");
            List<String> history = new ArrayList<>();
            if (historyStr != null && !historyStr.equals("[]")) {
                history = new ArrayList<>(Arrays.asList(historyStr.replace("[", "").replace("]", "").split(",")));
            }
            history.add(emotion);
            if (history.size() > 3) history.remove(0);
            map.put("recentEmotions", history.toString());
        } catch (Exception e) {
            map.put("recentEmotions", "[" + emotion + "]");
        }

        redisTemplate.opsForHash().putAll(key, map);
        redisTemplate.expire(key, TTL);
    }

    private void storePreferences(Long userId, Map<String, Object> prefs) {
        String key = PREFERENCE_KEY + userId;
        Map<String, String> stringPrefs = new HashMap<>();
        for (Map.Entry<String, Object> e : prefs.entrySet()) {
            stringPrefs.put(e.getKey(), e.getValue() == null ? "" : e.getValue().toString());
        }
        if (!stringPrefs.isEmpty()) {
            redisTemplate.opsForHash().putAll(key, stringPrefs);
            redisTemplate.expire(key, TTL);
        }
    }

    private void updateActiveStatus(Long userId) {
        String key = EMOTION_KEY + userId;
        redisTemplate.opsForHash().put(key, "lastActiveAt", LocalDateTime.now().toString());
        redisTemplate.opsForHash().put(key, "activeStatus", "online");
        redisTemplate.expire(key, TTL);
    }

    // ========== 读取（供 ProactivePushService 使用）==========
    /** 读取用户完整情感与偏好 */
    public Map<String, Object> getUserEmotionPreference(Long userId) {
        Map<String, Object> result = new HashMap<>();
        try {
            Map<Object, Object> rawEmotionMap = redisTemplate.opsForHash().entries(EMOTION_KEY + userId);
            Map<Object, Object> rawPrefMap = redisTemplate.opsForHash().entries(PREFERENCE_KEY + userId);
            for (Map.Entry<Object, Object> e : rawEmotionMap.entrySet()) {
                result.put(String.valueOf(e.getKey()), e.getValue());
            }
            for (Map.Entry<Object, Object> e : rawPrefMap.entrySet()) {
                result.put(String.valueOf(e.getKey()), e.getValue());
            }
        } catch (Exception e) {
            log.warn("【情感读取】失败 userId={}: {}", userId, e.getMessage());
        }
        return result;
    }

    /** 读取用户当前情绪 */
    public String getCurrentEmotion(Long userId) {
        try {
            Object emotion = redisTemplate.opsForHash().get(EMOTION_KEY + userId, "emotion");
            return emotion == null ? "未知" : emotion.toString();
        } catch (Exception e) {
            return "未知";
        }
    }

    /** 读取用户兴趣标签 */
    public List<String> getUserInterests(Long userId) {
        try {
            Object interests = redisTemplate.opsForHash().get(PREFERENCE_KEY + userId, "heritageLikes");
            if (interests == null) return Collections.emptyList();
            String str = interests.toString();
            str = str.replace("[", "").replace("]", "").trim();
            if (str.isEmpty()) return Collections.emptyList();
            return Arrays.stream(str.split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList());
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /** 读取用户出行需求 */
    public List<String> getUserTravelNeeds(Long userId) {
        try {
            Object needs = redisTemplate.opsForHash().get(PREFERENCE_KEY + userId, "travelNeeds");
            if (needs == null) return Collections.emptyList();
            String str = needs.toString().replace("[", "").replace("]", "").trim();
            if (str.isEmpty()) return Collections.emptyList();
            return Arrays.stream(str.split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList());
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /** 读取位置偏好 */
    public String getUserLocation(Long userId) {
        try {
            Object loc = redisTemplate.opsForHash().get(PREFERENCE_KEY + userId, "location");
            return loc == null ? "" : loc.toString();
        } catch (Exception e) {
            return "";
        }
    }

    // ========== 推送队列（供前端拉取）==========
    /**
     * 添加推送内容到用户 Redis 队列
     */
    public void enqueuePush(Long userId, String pushType, String title, String content,
                            String targetId, String targetUrl) {
        try {
            Map<String, String> pushData = new HashMap<>();
            pushData.put("type", pushType);
            pushData.put("title", title);
            pushData.put("content", content);
            pushData.put("targetId", targetId == null ? "" : targetId);
            pushData.put("targetUrl", targetUrl == null ? "" : targetUrl);
            pushData.put("pushTime", LocalDateTime.now().toString());

            String json = mapToJson(pushData);
            String key = PUSH_QUEUE_KEY + userId;
            // 从左侧插入（最新的在前面）
            redisTemplate.opsForList().leftPush(key, json);
            // 最多保留10条
            redisTemplate.opsForList().trim(key, 0, 9);
            redisTemplate.expire(key, Duration.ofDays(7));
            log.info("【推送队列】已入队 userId={}, title={}", userId, title);
        } catch (Exception e) {
            log.warn("【推送队列】入队失败 userId={}: {}", userId, e.getMessage());
        }
    }

    /**
     * 读取并移除所有待推送消息（前端拉取时调用）
     */
    public List<Map<String, String>> dequeueAllPush(Long userId) {
        List<Map<String, String>> results = new ArrayList<>();
        try {
            String key = PUSH_QUEUE_KEY + userId;
            List<String> items = redisTemplate.opsForList().range(key, 0, -1);
            if (items == null || items.isEmpty()) return results;
            for (String json : items) {
                results.add(jsonToMap(json));
            }
            // 拉取后清空队列（已展示过，不重复展示）
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("【推送队列】读取失败 userId={}: {}", userId, e.getMessage());
        }
        return results;
    }

    /**
     * 检查是否有待推送（不删除）
     */
    public boolean hasPendingPush(Long userId) {
        try {
            Long size = redisTemplate.opsForList().size(PUSH_QUEUE_KEY + userId);
            return size != null && size > 0;
        } catch (Exception e) {
            return false;
        }
    }

    // ========== 工具方法 ==========
    @SuppressWarnings("unchecked")
    private Set<String> loadStringSet(Map<String, Object> prefs, String key) {
        Object val = prefs.get(key);
        if (val == null) return new LinkedHashSet<>();
        if (val instanceof List) {
            return new LinkedHashSet<>((List<String>) val);
        }
        String str = val.toString().replace("[", "").replace("]", "").trim();
        if (str.isEmpty()) return new LinkedHashSet<>();
        return new LinkedHashSet<>(Arrays.asList(str.split(",")));
    }

        private String mapToJson(Map<String, String> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            log.error("【JSON序列化失败】: {}", e.getMessage());
            return "{}";
        }
    }

private Map<String, String> jsonToMap(String json) {
        Map<String, String> map = new HashMap<>();
        if (json == null || json.isEmpty() || json.equals("{}")) return map;
        json = json.trim();
        if (json.startsWith("{")) json = json.substring(1);
        if (json.endsWith("}")) json = json.substring(0, json.length() - 1);
        // 简单解析：key:value (不考虑嵌套逗号)
        String[] pairs = json.split(",");
        for (String pair : pairs) {
            int colonIdx = pair.indexOf(':');
            if (colonIdx < 0) continue;
            String k = pair.substring(0, colonIdx).trim().replace("\"", "");
            String v = pair.substring(colonIdx + 1).trim().replace("\"", "");
            map.put(k, v);
        }
        return map;
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }
}
