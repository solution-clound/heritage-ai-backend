package com.example.heritage.controller;

import com.example.heritage.common.Result;
import com.example.heritage.util.JwtTokenUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.concurrent.TimeUnit;

@Slf4j
@RestController
@RequestMapping("/user/behavior")
@RequiredArgsConstructor
@CrossOrigin(origins = "*", maxAge = 3600, allowedHeaders = "*")
public class UserBehaviorController {

    private final StringRedisTemplate redisTemplate;

    private static final String BEHAVIOR_KEY_PREFIX = "user:behavior:";
    private static final long BEHAVIOR_EXPIRE_DAYS = 30;

    /**
     * 记录用户行为
     */
    @PostMapping(value = "/track", consumes = "application/json", produces = "application/json")
    public ResponseEntity<Result<Void>> track(@RequestBody Map<String, Object> params) {
        try {
            Long userId = JwtTokenUtils.getCurrentUserId();
            log.info("track被调用，userId={}, params={}", userId, params);

            if (userId == null) {
                log.warn("用户未登录，跳过行为记录");
                return ResponseEntity.ok(Result.success());
            }

            String behaviorType = (String) params.get("behaviorType");
            String targetId = params.get("targetId") != null ? params.get("targetId").toString() : "";
            String targetName = (String) params.get("targetName");
            String extraInfo = (String) params.get("extraInfo");

            String behaviorKey = BEHAVIOR_KEY_PREFIX + userId;
            String behaviorData = behaviorType + "|" + targetId + "|" + targetName + "|" + extraInfo + "|" + System.currentTimeMillis();

            redisTemplate.opsForZSet().add(behaviorKey, behaviorData, System.currentTimeMillis());
            redisTemplate.expire(behaviorKey, BEHAVIOR_EXPIRE_DAYS, TimeUnit.DAYS);

            Long size = redisTemplate.opsForZSet().size(behaviorKey);
            if (size != null && size > 1000) {
                redisTemplate.opsForZSet().removeRange(behaviorKey, 0, size - 1001);
            }

            log.info("记录行为成功: userId={}, type={}, target={}", userId, behaviorType, targetName);
            return ResponseEntity.ok(Result.success());
        } catch (Exception e) {
            log.error("记录行为失败: params={}", params, e);
            return ResponseEntity.badRequest().body(Result.error("记录失败: " + e.getMessage()));
        }
    }

    /**
     * 获取用户偏好分析
     */
    @GetMapping("/preference")
    public Result<Map<String, Object>> preference() {
        try {
            Long userId = JwtTokenUtils.getCurrentUserId();
            if (userId == null) {
                return Result.success(new HashMap<>());
            }

            Map<String, Object> result = new HashMap<>();
            String behaviorKey = BEHAVIOR_KEY_PREFIX + userId;
            long thirtyDaysAgo = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000);

            Set<String> behaviors = redisTemplate.opsForZSet().rangeByScore(behaviorKey, thirtyDaysAgo, Double.MAX_VALUE);

            if (behaviors == null || behaviors.isEmpty()) {
                return Result.success(result);
            }

            Map<String, Long> skillCount = new HashMap<>();
            Map<String, Long> venueCount = new HashMap<>();

            for (String behavior : behaviors) {
                String[] parts = behavior.split("\\|");
                if (parts.length < 4) continue;

                String type = parts[0];
                String targetName = parts[2];
                String extraInfo = parts[3];

                if ("view_heritage".equals(type) && !extraInfo.isEmpty()) {
                    skillCount.put(extraInfo, skillCount.getOrDefault(extraInfo, 0L) + 1);
                }
                if ("view_inheritor".equals(type) && !targetName.isEmpty()) {
                    skillCount.put(targetName, skillCount.getOrDefault(targetName, 0L) + 1);
                }
                if (("view_activity".equals(type) || "view_course".equals(type)) && !extraInfo.isEmpty()) {
                    venueCount.put(extraInfo, venueCount.getOrDefault(extraInfo, 0L) + 1);
                }
            }

            if (!skillCount.isEmpty()) {
                String topSkill = skillCount.entrySet().stream()
                        .max(Map.Entry.comparingByValue())
                        .map(Map.Entry::getKey).orElse("");
                result.put("heritageType", topSkill);
            }

            if (!venueCount.isEmpty()) {
                String topVenue = venueCount.entrySet().stream()
                        .max(Map.Entry.comparingByValue())
                        .map(Map.Entry::getKey).orElse("");
                result.put("venue", topVenue);
            }

            result.put("viewCount", behaviors.size());
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取偏好失败", e);
            return Result.error("获取失败: " + e.getMessage());
        }
    }

    /**
     * 测试接口
     */
    @GetMapping("/test")
    public Result<String> test() {
        return Result.success("Controller is working!");
    }
}