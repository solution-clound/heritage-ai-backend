package com.example.heritage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.heritage.entity.UserBehavior;
import com.example.heritage.mapper.UserBehaviorMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserBehaviorService {

    private final UserBehaviorMapper behaviorMapper;
    private final StringRedisTemplate redisTemplate;
    private final UserPreferenceService userPreferenceService;

    private static final String REDIS_PREFERENCE_KEY = "user:preference:";

    /**
     * 记录用户行为
     */
    @Transactional
    public void saveBehavior(Long userId, String behaviorType, String targetId, String targetName, String extraInfo) {
        try {
            log.info("保存用户行为: userId={}, type={}, targetId={}, targetName={}, extraInfo={}",
                    userId, behaviorType, targetId, targetName, extraInfo);

            // 检查是否最近已记录过相同行为，避免重复
            UserBehavior existing = behaviorMapper.selectOne(
                    new LambdaQueryWrapper<UserBehavior>()
                            .eq(UserBehavior::getUserId, userId)
                            .eq(UserBehavior::getBehaviorType, behaviorType)
                            .eq(UserBehavior::getTargetId, targetId)
                            .orderByDesc(UserBehavior::getCreateTime)
                            .last("LIMIT 1")
            );

            if (existing != null && existing.getCreateTime() != null) {
                // 如果30分钟内重复访问同一内容，不再记录
                if (existing.getCreateTime().isAfter(LocalDateTime.now().minusMinutes(30))) {
                    log.info("30分钟内已记录过相同行为，跳过");
                    return;
                }
            }

            UserBehavior behavior = UserBehavior.builder()
                    .userId(userId)
                    .behaviorType(behaviorType)
                    .targetId(targetId)
                    .targetName(targetName)
                    .extraInfo(extraInfo)
                    .createTime(LocalDateTime.now())
                    .build();

            behaviorMapper.insert(behavior);
            log.info("记录用户行为成功，userId: {}, type: {}, target: {}", userId, behaviorType, targetName);
        } catch (Exception e) {
            log.error("保存用户行为失败: userId={}, type={}, targetId={}, targetName={}, extraInfo={}, error={}",
                    userId, behaviorType, targetId, targetName, extraInfo, e.getMessage(), e);
            throw e;
        }
    }

    /**
     * 分析用户偏好（优先读Redis，其次读MySQL）
     * 返回的 map 包含: heritageType, favoriteSkill, venue, location, behaviorCount
     */
    public Map<String, Object> analyzePreferences(Long userId) {
        Map<String, Object> result = new HashMap<>();

        // ===== 第一步：读 Redis =====
        String redisKey = REDIS_PREFERENCE_KEY + userId;
        try {
            String redisValue = redisTemplate.opsForValue().get(redisKey);
            if (redisValue != null && !redisValue.isBlank()) {
                log.info("【偏好分析】从Redis读取，key={}, value={}", redisKey, redisValue);
                // 格式: "城市 区县|timestamp"  或  "城市|timestamp"
                String[] parts = redisValue.split("\\|");
                String location = parts[0].trim(); // 如 "广州市 黄埔区"
                if (!location.isEmpty()) {
                    result.put("location", location);
                    // 从 location 中提取城市/区域
                    if (location.contains("黄埔")) {
                        result.put("venue", "黄埔区");
                    } else if (location.contains("天河")) {
                        result.put("venue", "天河区");
                    } else if (location.contains("越秀")) {
                        result.put("venue", "越秀区");
                    } else if (location.contains("番禺")) {
                        result.put("venue", "番禺区");
                    } else if (location.contains("海珠")) {
                        result.put("venue", "海珠区");
                    } else if (location.contains("白云")) {
                        result.put("venue", "白云区");
                    }
                    // 城市名作为 location 保留
                    result.put("location", location);
                }
                result.put("behaviorCount", 1);
                result.put("source", "redis");
                result.put("emotion", analyzeEmotionalState(userId));
                log.info("【偏好分析】Redis偏好解析结果: {}", result);
                return result;
            }
        } catch (Exception e) {
            log.warn("【偏好分析】读取Redis偏好失败: {}", e.getMessage());
        }

        // ===== 第二步：读 MySQL UserPreference 表 =====
        try {
            var preference = userPreferenceService.getPreference(userId);
            if (preference != null) {
                log.info("【偏好分析】从MySQL读取偏好: heritageType={}, favoriteSkill={}, venue={}, location={}",
                        preference.getHeritageType(), preference.getFavoriteSkill(),
                        preference.getVenue(), preference.getLocation());
                if (preference.getHeritageType() != null && !preference.getHeritageType().isBlank()) {
                    result.put("heritageType", preference.getHeritageType());
                }
                if (preference.getFavoriteSkill() != null && !preference.getFavoriteSkill().isBlank()) {
                    result.put("favoriteSkill", preference.getFavoriteSkill());
                }
                if (preference.getVenue() != null && !preference.getVenue().isBlank()) {
                    result.put("venue", preference.getVenue());
                }
                if (preference.getLocation() != null && !preference.getLocation().isBlank()) {
                    result.put("location", preference.getLocation());
                }
                result.put("behaviorCount", 1);
                result.put("source", "mysql");
                result.put("emotion", analyzeEmotionalState(userId));
                if (!result.isEmpty()) {
                    return result;
                }
            }
        } catch (Exception e) {
            log.warn("【偏好分析】读取MySQL偏好失败: {}", e.getMessage());
        }

        // ===== 第三步：回退到 UserBehavior 表（30天统计） =====
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        List<UserBehavior> behaviors = behaviorMapper.selectList(
                new LambdaQueryWrapper<UserBehavior>()
                        .eq(UserBehavior::getUserId, userId)
                        .ge(UserBehavior::getCreateTime, thirtyDaysAgo)
                        .orderByDesc(UserBehavior::getCreateTime)
        );

        if (behaviors.isEmpty()) {
            result.put("emotion", analyzeEmotionalState(userId));
            return result;
        }

        // 分析非遗类型偏好
        List<String> heritageTypes = behaviors.stream()
                .filter(b -> "view_heritage".equals(b.getBehaviorType()))
                .map(UserBehavior::getExtraInfo)
                .filter(info -> info != null && !info.isEmpty())
                .collect(Collectors.toList());

        if (!heritageTypes.isEmpty()) {
            String mostCommonType = heritageTypes.stream()
                    .collect(Collectors.groupingBy(s -> s, Collectors.counting()))
                    .entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse("");
            result.put("heritageType", mostCommonType);
        }

        // 分析喜欢的技艺
        List<UserBehavior> skillBehaviors = behaviors.stream()
                .filter(b -> "view_heritage".equals(b.getBehaviorType())
                        || "view_inheritor".equals(b.getBehaviorType()))
                .collect(Collectors.toList());

        if (!skillBehaviors.isEmpty()) {
            List<String> skillNames = skillBehaviors.stream()
                    .map(UserBehavior::getTargetName)
                    .filter(name -> name != null && !name.isEmpty())
                    .collect(Collectors.toList());
            if (!skillNames.isEmpty()) {
                String topSkill = skillNames.stream()
                        .collect(Collectors.groupingBy(s -> s, Collectors.counting()))
                        .entrySet().stream()
                        .max(Map.Entry.comparingByValue())
                        .map(Map.Entry::getKey)
                        .orElse("");
                result.put("favoriteSkill", topSkill);
            }
        }

        // 分析场馆偏好
        List<String> venueBehaviors = behaviors.stream()
                .filter(b -> "view_activity".equals(b.getBehaviorType())
                        || "view_course".equals(b.getBehaviorType()))
                .map(UserBehavior::getExtraInfo)
                .filter(info -> info != null && !info.isEmpty())
                .collect(Collectors.toList());

        if (!venueBehaviors.isEmpty()) {
            String topVenue = venueBehaviors.stream()
                    .collect(Collectors.groupingBy(s -> s, Collectors.counting()))
                    .entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse("");
            result.put("venue", topVenue);
        }

        result.put("viewCount", behaviors.size());
        result.put("behaviorCount", behaviors.size());
        result.put("source", "behavior");

        // 分析当前情绪状态并加入结果
        String emotion = analyzeEmotionalState(userId);
        result.put("emotion", emotion);
        log.info("【偏好分析】用户情绪状态: {}", emotion);


        // 如果从行为分析出了偏好，写回 MySQL UserPreference 表（供后续快速读取）
        if (result.containsKey("heritageType") || result.containsKey("favoriteSkill") || result.containsKey("venue")) {
            try {
                userPreferenceService.savePreference(
                        userId,
                        (String) result.get("heritageType"),
                        (String) result.get("favoriteSkill"),
                        (String) result.get("venue"),
                        (String) result.get("location"),
                        null
                );
                log.info("【偏好分析】行为偏好已回写到UserPreference表，userId={}", userId);
            } catch (Exception e) {
                log.warn("【偏好分析】回写偏好失败: {}", e.getMessage());
            }
        }

        return result;
    }

    /**
     * 分析用户当前情绪状态（基于最近浏览行为）
     * @return 情绪状态: "愉悦", "平静", "好奇", "压力", "无聊", "未知"
     */
    public String analyzeEmotionalState(Long userId) {
        try {
            // 只看最近1小时的行为
            LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
            List<UserBehavior> recentBehaviors = behaviorMapper.selectList(
                    new LambdaQueryWrapper<UserBehavior>()
                            .eq(UserBehavior::getUserId, userId)
                            .ge(UserBehavior::getCreateTime, oneHourAgo)
                            .orderByDesc(UserBehavior::getCreateTime)
            );

            if (recentBehaviors.isEmpty()) {
                return "未知";
            }

            int totalActions = recentBehaviors.size();

            // 统计各类型行为次数
            int viewHeritage = 0, viewActivity = 0, viewCourse = 0, viewInheritor = 0, viewProduct = 0;
            for (UserBehavior b : recentBehaviors) {
                String type = b.getBehaviorType();
                if (type == null) continue;
                switch (type) {
                    case "view_heritage" -> viewHeritage++;
                    case "view_activity" -> viewActivity++;
                    case "view_course" -> viewCourse++;
                    case "view_inheritor" -> viewInheritor++;
                    case "view_product" -> viewProduct++;
                }
            }

            // 情绪推断规则
            // 高频浏览活动/课程/商品，且数量多 → 愉悦/好奇
            if (totalActions >= 5 && (viewActivity >= 2 || viewCourse >= 2 || viewProduct >= 2)) {
                return "愉悦";
            }
            // 浏览了很多非遗项目+传承人 → 好奇/好学
            if (viewHeritage >= 3 && viewInheritor >= 1) {
                return "好奇";
            }
            // 只看不买，行为少 → 平静/无聊
            if (totalActions <= 2) {
                return "平静";
            }
            // 浏览了课程为主 → 认真学习状态
            if (viewCourse >= 2 && viewCourse > viewProduct) {
                return "平静";
            }
            // 有购买行为 → 愉悦/满足
            if (recentBehaviors.stream().anyMatch(b -> "purchase".equals(b.getBehaviorType()))) {
                return "愉悦";
            }
            // 浏览非遗+传承人为主 → 好奇
            if (viewHeritage >= 2 || viewInheritor >= 2) {
                return "好奇";
            }

            return "平静";
        } catch (Exception e) {
            log.warn("【情绪分析】失败: {}", e.getMessage());
            return "未知";
        }
    }

    

    /**
     * 获取用户最近的行为列表
     */
    public List<UserBehavior> getRecentBehaviors(Long userId, int limit) {
        return behaviorMapper.selectList(
                new LambdaQueryWrapper<UserBehavior>()
                        .eq(UserBehavior::getUserId, userId)
                        .orderByDesc(UserBehavior::getCreateTime)
                        .last("LIMIT " + limit)
        );
    }
}
