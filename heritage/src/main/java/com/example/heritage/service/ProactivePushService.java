package com.example.heritage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.heritage.entity.Activity;
import com.example.heritage.entity.User;
import com.example.heritage.mapper.ActivityMapper;
import com.example.heritage.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProactivePushService {

    private final UserMapper userMapper;
    private final ActivityMapper activityMapper;
    private final UserNotificationService notificationService;
    private final UserBehaviorService behaviorService;
    private final StringRedisTemplate redisTemplate;
    private final EmotionExtractorService emotionExtractorService;

    private static final String REDIS_PREF_KEY = "user:preference:";
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * 每日主动推送 - 根据用户偏好推荐路线
     * Cron: 每天 9:00 执行
     */
    @Scheduled(cron = "0 0 9 * * ?")
    public void dailyPush() {
        log.info("【主动推送】每日推送任务启动");
        int count = pushToAllUsers();
        log.info("【主动推送】每日推送任务完成，共推送 {} 条通知", count);
    }

    /**
     * 每周一早上10点推送本周活动精选
     * Cron: 每周一 10:00 执行
     */
    @Scheduled(cron = "0 0 10 ? * MON")
    public void weeklyActivityPush() {
        log.info("【主动推送】每周活动精选推送任务启动");
        int count = pushToAllUsers();
        log.info("【主动推送】每周活动精选推送完成，共推送 {} 条通知", count);
    }


    /**
     * 给所有活跃用户推送匹配的活动中的一条
     */
    public int pushToAllUsers() {
        int totalPushed = 0;

        // 1. 找到所有有位置偏好的用户（Redis 中有 key）
        Set<Long> userIds = getUsersWithPreferences();
        log.info("【主动推送】找到 {} 个有位置偏好的用户", userIds.size());

        for (Long userId : userIds) {
            try {
                // 每天每用户最多一条推送
                if (notificationService.hasPushToday(userId, "activity")) {
                    continue;
                }

                // 读取用户偏好
                Map<String, Object> prefs = readUserPreference(userId);
                String location = (String) prefs.get("location");
                String heritageType = (String) prefs.getOrDefault("heritageType", "").toString();

                // 查询匹配的活动（位置相关 or 类型相关）
                List<Activity> matchedActivities = findMatchedActivities(location, heritageType);
                if (matchedActivities.isEmpty()) {
                    continue;
                }

                // 选一条最适合的推送给用户
                Activity best = selectBestActivity(matchedActivities, prefs);
                pushActivityNotification(userId, best);
                totalPushed++;

            } catch (Exception e) {
                log.warn("【主动推送】处理用户 {} 时异常: {}", userId, e.getMessage());
            }
        }
        return totalPushed;
    }

    /**
     * 每周活动精选推送
     */
    public int pushWeeklyActivities() {
        int totalPushed = 0;
        Set<Long> userIds = getUsersWithPreferences();

        for (Long userId : userIds) {
            try {
                if (notificationService.hasPushToday(userId, "activity")) {
                    continue;
                }

                Map<String, Object> prefs = readUserPreference(userId);
                String location = (String) prefs.get("location");
                String heritageType = prefs.getOrDefault("heritageType", "").toString();

                // 查找本周内开始的活动
                List<Activity> weekActivities = findThisWeekActivities(location, heritageType);
                if (weekActivities.isEmpty()) {
                    continue;
                }

                // 选最热门的（按浏览/报名量粗筛，这里取第一条）
                Activity best = weekActivities.get(0);
                pushActivityNotification(userId, best);
                totalPushed++;

            } catch (Exception e) {
                log.warn("【主动推送】处理用户 {} 时异常: {}", userId, e.getMessage());
            }
        }
        return totalPushed;
    }

    // ========== 私有辅助方法 ==========

    /**
     * 扫描 Redis，找到所有有偏好的用户 ID
     */
    private Set<Long> getUsersWithPreferences() {
        Set<String> keys = redisTemplate.keys(REDIS_PREF_KEY + "*");
        if (keys == null || keys.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Long> userIds = new HashSet<>();
        for (String key : keys) {
            try {
                String uidStr = key.replace(REDIS_PREF_KEY, "");
                userIds.add(Long.parseLong(uidStr));
            } catch (NumberFormatException ignored) {}
        }
        return userIds;
    }

    /**
     * 读取用户在 Redis 中的偏好
     */
    private Map<String, Object> readUserPreference(Long userId) {
        Map<String, Object> result = new HashMap<>();
        String redisKey = REDIS_PREF_KEY + userId;
        try {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (value != null && value.contains("|")) {
                String[] parts = value.split("\\|");
                String loc = parts[0].trim();
                result.put("location", loc);
                // 从 location 推断区域
                if (loc.contains("黄埔")) result.put("venue", "黄埔区");
                else if (loc.contains("天河")) result.put("venue", "天河区");
                else if (loc.contains("越秀")) result.put("venue", "越秀区");
                else if (loc.contains("番禺")) result.put("venue", "番禺区");
                else if (loc.contains("海珠")) result.put("venue", "海珠区");
                else if (loc.contains("白云")) result.put("venue", "白云区");
            }
        } catch (Exception e) {
            log.warn("【主动推送】读取用户 {} Redis 偏好失败: {}", userId, e.getMessage());
        }
        return result;
    }

    /**
     * 根据用户位置和兴趣类型，查找匹配的活动
     */
    private List<Activity> findMatchedActivities(String location, String heritageType) {
        LambdaQueryWrapper<Activity> wrapper = new LambdaQueryWrapper<>();
        // 只推正在进行或即将开始的
        wrapper.ge(Activity::getEndTime, LocalDateTime.now())
                .le(Activity::getStartTime, LocalDateTime.now().plusDays(30))
                .eq(Activity::getStatus, 1) // 状态：报名中
                .orderByDesc(Activity::getCreateTime)
                .last("LIMIT 50");

        List<Activity> activities = activityMapper.selectList(wrapper);
        if (activities.isEmpty()) return Collections.emptyList();

        // 位置过滤
        if (location != null && !location.isBlank()) {
            final String loc = location;
            activities = activities.stream()
                    .filter(a -> a.getLocation() != null && a.getLocation().contains(loc.substring(0, Math.min(2, loc.length()))))
                    .collect(Collectors.toList());
        }

        return activities;
    }

    /**
     * 查找本周内开始的活动
     */
    private List<Activity> findThisWeekActivities(String location, String heritageType) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime endOfWeek = now.plusDays(7);

        LambdaQueryWrapper<Activity> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(Activity::getStartTime, now)
                .le(Activity::getStartTime, endOfWeek)
                .eq(Activity::getStatus, 1)
                .orderByAsc(Activity::getStartTime)
                .last("LIMIT 20");

        List<Activity> activities = activityMapper.selectList(wrapper);

        if (location != null && !location.isBlank()) {
            final String loc = location;
            activities = activities.stream()
                    .filter(a -> a.getLocation() != null && a.getLocation().contains(loc.substring(0, Math.min(2, loc.length()))))
                    .collect(Collectors.toList());
        }
        return activities;
    }

    /**
     * 根据用户偏好选择最合适的一条活动
     */
    private Activity selectBestActivity(List<Activity> activities, Map<String, Object> prefs) {
        // 优先选择用户喜爱场馆所在的的活动
        String venue = (String) prefs.get("venue");
        if (venue != null && !venue.isBlank()) {
            for (Activity a : activities) {
                if (a.getLocation() != null && a.getLocation().contains(venue)) {
                    return a;
                }
            }
        }
        // 默认取第一条（最新的）
        return activities.get(0);
    }

    /**
     * 推送单条活动通知
     */
    @Transactional
    public void pushActivityNotification(Long userId, Activity activity) {
        String title = buildSlogan(activity);
        String content = String.format("「%s」%s\n📍 %s\n🗓 %s 至 %s\n\n点击查看详情并报名",
                activity.getTitle(),
                activity.getDescription() != null ? activity.getDescription().substring(0, Math.min(60, activity.getDescription().length())) : "",
                activity.getLocation(),
                activity.getStartTime().format(DF),
                activity.getEndTime().format(DF));

        String targetUrl = "/activity-detail?id=" + activity.getId();

        notificationService.pushNotification(
                userId, "activity", title, content,
                activity.getId(), targetUrl
        );

        // 同时写入 Redis 推送队列（前端 AI 消息展示）
        try {
            emotionExtractorService.enqueuePush(
                    userId, "activity", title, content,
                    activity.getId() != null ? activity.getId().toString() : null,
                    targetUrl
            );
        } catch (Exception e) {
            log.warn("【主动推送】写入Redis队列失败 userId={}: {}", userId, e.getMessage());
        }
    }

    /**
     * 根据节气/节日生成个性化 slogan
     */
    private String buildSlogan(Activity activity) {
        LocalDate today = LocalDate.now();
        int month = today.getMonthValue();
        int day = today.getDayOfYear();

        // 节气歌谣
        String solarTerm = getCurrentSolarTerm(today);

        // 节气问候 + 活动
        if (solarTerm != null) {
            return String.format("【%s到啦】%s 推荐", solarTerm, activity.getTitle());
        }
        // 月份节日
        if (month == 5 && day >= 1 && day <= 5) return "【五一假期】这些活动别错过！";
        if (month == 10 && day >= 1 && day <= 7) return "【国庆出游】精选非遗体验推荐给你";
        if (month == 6 && day >= 1 && day <= 21) return "【端午安康】来体验传统非遗文化吧";
        if (month == 9 && day >= 15 && day <= 21) return "【中秋佳节】共赏非遗之美";

        // 默认
        return "今日推荐 | " + activity.getTitle();
    }

    /**
     * 根据日期判断当前节气
     */
    private String getCurrentSolarTerm(LocalDate date) {
        // 简化版：主要节气（按公历近似日期）
        Map<String, int[]> terms = new LinkedHashMap<>();
        terms.put("立春", new int[]{2, 3});
        terms.put("雨水", new int[]{2, 18});
        terms.put("惊蛰", new int[]{3, 5});
        terms.put("春分", new int[]{3, 20});
        terms.put("清明", new int[]{4, 4});
        terms.put("谷雨", new int[]{4, 19});
        terms.put("立夏", new int[]{5, 5});
        terms.put("小满", new int[]{5, 20});
        terms.put("芒种", new int[]{6, 5});
        terms.put("夏至", new int[]{6, 21});
        terms.put("小暑", new int[]{7, 6});
        terms.put("大暑", new int[]{7, 22});
        terms.put("立秋", new int[]{8, 7});
        terms.put("处暑", new int[]{8, 22});
        terms.put("白露", new int[]{9, 7});
        terms.put("秋分", new int[]{9, 22});
        terms.put("寒露", new int[]{10, 8});
        terms.put("霜降", new int[]{10, 23});
        terms.put("立冬", new int[]{11, 7});
        terms.put("小雪", new int[]{11, 22});
        terms.put("大雪", new int[]{12, 6});
        terms.put("冬至", new int[]{12, 21});

        int m = date.getMonthValue();
        int d = date.getDayOfMonth();

        for (Map.Entry<String, int[]> entry : terms.entrySet()) {
            int[] md = entry.getValue();
            if (md[0] == m && Math.abs(md[1] - d) <= 2) {
                return entry.getKey();
            }
        }
        return null;
    }
}
