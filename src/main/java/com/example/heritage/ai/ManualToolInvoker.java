package com.example.heritage.ai;

import com.example.heritage.dto.response.HeritageItemDetailResponseDTO;
import com.example.heritage.dto.response.InheritorResponseDTO;
import com.example.heritage.dto.response.ActivityResponseDTO;
import com.example.heritage.dto.response.CourseResponseDTO;
import com.example.heritage.dto.response.ShopProductListResponseDTO;
import com.example.heritage.entity.Course;
import com.example.heritage.entity.HeritageItem;
import com.example.heritage.entity.Inheritor;
import com.example.heritage.mapper.CourseMapper;
import com.example.heritage.mapper.HeritageItemMapper;
import com.example.heritage.mapper.InheritorMapper;
import com.example.heritage.service.HeritageItemService;
import com.example.heritage.service.InheritorService;
import com.example.heritage.service.ActivityService;
import com.example.heritage.service.CourseService;
import com.example.heritage.service.ShopProductService;
import com.alibaba.fastjson2.JSON;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 手动工具调用器
 *
 * 由于 LangChain4j 1.0.1-beta6 的 tool calling 在 qwen-plus 上不稳定，
 * 改用手动方式：根据用户意图直接调用对应的 Service 方法，
 * 把结果 JSON 拼进 prompt 送给 AI。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ManualToolInvoker {

        @Autowired
        private HeritageItemService heritageItemService;

        @Autowired
        private InheritorService inheritorService;

        @Autowired
        private ActivityService activityService;

        @Autowired
        private CourseService courseService;

        @Autowired
        private ShopProductService shopProductService;

        @Autowired
        private CourseMapper courseMapper;

        @Autowired
        private HeritageItemMapper heritageItemMapper;

        @Autowired
        private InheritorMapper inheritorMapper;

        /**
         * 根据用户消息判断需要查哪些工具，返回拼接好的上下文文本
         * @param userMessage 用户原始消息
         * @param userPreferences 用户偏好（从 Redis/UserBehaviorService 获取），可传 null
         */
        public String invokeAndBuildContext(String userMessage, Map<String, Object> userPreferences, String recentChatContext) {
                log.info("【ManualToolInvoker】✅ 被调用！userMessage: {}, preferences: {}",
                        userMessage, userPreferences != null ? userPreferences.toString() : "null");
                String lower = userMessage.toLowerCase();
                StringBuilder context = new StringBuilder();

                // 附上最近对话上下文，供AI识别用户当前情绪
                if (recentChatContext != null && !recentChatContext.isBlank()) {
                    context.append("【最近对话上下文】（请据此判断用户当前情绪状态）\n").append(recentChatContext).append("\n\n");
                }

                // 如果有用户偏好，追加到上下文开头
                if (userPreferences != null && !userPreferences.isEmpty()) {
                        context.append("【用户偏好参考】（请在推荐时优先结合以下偏好】\n");
                        if (userPreferences.get("heritageType") != null) {
                                context.append("- 喜欢的非遗类型：").append(userPreferences.get("heritageType")).append("\n");
                        }
                        if (userPreferences.get("favoriteSkill") != null) {
                                context.append("- 喜欢的技艺/项目：").append(userPreferences.get("favoriteSkill")).append("\n");
                        }
                        if (userPreferences.get("venue") != null) {
                                context.append("- 喜欢的场馆/地点：").append(userPreferences.get("venue")).append("\n");
                        }
                        if (userPreferences.get("behaviorCount") != null) {
                                context.append("- 有效行为记录数：").append(userPreferences.get("behaviorCount")).append("条\n");
                        }
                        context.append("\n");
                }

                // ===== 推荐类意图：主动查询真实数据 =====
                boolean isRecommendIntent = lower.contains("推荐") || lower.contains("建议")
                        || lower.contains("有什么好") || lower.contains("有什么推荐")
                        || lower.contains("能推荐") || lower.contains("想了解")
                        || (lower.contains("的") && lower.contains("吗"));

                if (isRecommendIntent) {
                        // 查询正在进行的活动（直接用真实数据库数据）
                        String activities = getOngoingActivities();
                        if (!activities.isEmpty()) {
                                context.append("【数据库查询结果 - 正在进行/即将开始的非遗活动】\n")
                                        .append(activities).append("\n\n");
                        }
                        // 查询全部课程（传入通配符，LangChain4j的ManualToolInvoker不走like，直接查全表）
                        String courses = searchCoursesRecommend();
                        if (!courses.isEmpty()) {
                                context.append("【数据库查询结果 - 全部可报名课程】\n")
                                        .append(courses).append("\n\n");
                        }
                        // 查询非遗项目
                        String items = searchHeritageItemsRecommend();
                        if (!items.isEmpty()) {
                                context.append("【数据库查询结果 - 非遗项目列表】\n")
                                        .append(items).append("\n\n");
                        }
                        // 查询传承人
                        String inheritors = searchInheritorsRecommend();
                        if (!inheritors.isEmpty()) {
                                context.append("【数据库查询结果 - 传承人】\n")
                                        .append(inheritors).append("\n\n");
                        }
                        // 如果以上都没有，返回提示
                        if (context.length() == 0) {
                                context.append("【数据库查询结果】当前系统中暂无非遗活动、课程或项目记录，请告知用户相关数据正在录入中。");
                        }
                        // 追加偏好+情绪提示给 AI
                        if (userPreferences != null && !userPreferences.isEmpty()) {
                                context.append("\n【重要】以上推荐请优先结合用户的偏好和当前情绪：");
                                if (userPreferences.get("favoriteSkill") != null) {
                                        context.append("用户偏爱【").append(userPreferences.get("favoriteSkill")).append("】，");
                                }
                                if (userPreferences.get("heritageType") != null) {
                                        context.append("喜欢的非遗类型是【").append(userPreferences.get("heritageType")).append("】，");
                                }
                                if (userPreferences.get("emotion") != null) {
                                        String emotion = (String) userPreferences.get("emotion");
                                        String toneHint = switch (emotion) {
                                                case "愉悦"  -> "语气可以轻松活泼，多推荐有趣的体验";
                                                case "好奇"  -> "语气可以满足求知欲，多讲文化故事和背景";
                                                case "平静"  -> "语气平和，推荐经典稳妥的内容";
                                                case "压力"  -> "语气温暖舒缓，多推荐放松解压类活动";
                                                case "无聊"  -> "语气有趣，推荐新鲜刺激的体验";
                                                default      -> "语气自然";
                                        };
                                        context.append("当前情绪状态【").append(emotion).append("】，").append(toneHint).append("。");
                                }
                                context.append("\n");
                        }
                        log.info("【ManualToolInvoker】推荐意图检测到，查询完成，上下文长度: {}", context.length());
                        return context.toString();
                }

                // 传承人查询
                if (lower.contains("传承人") || lower.contains("大师")) {
                        String keyword = extractKeywordBefore(userMessage, new String[]{"传承人", "大师"});
                        if (keyword != null && !keyword.isEmpty()) {
                                log.info("【ManualToolInvoker】检测到传承人查询，keyword: {}", keyword);
                                String result = searchInheritors(keyword);
                                if (!result.isEmpty()) {
                                        context.append("【数据库查询结果 - 传承人】\n")
                                                .append(result).append("\n\n");
                                }
                        }
                }

                // 非遗项目查询
                if (lower.contains("非遗") || lower.contains("项目") || lower.contains("技艺")) {
                        String keyword = extractKeywordBefore(userMessage, new String[]{"非遗", "项目", "技艺"});
                        if (keyword != null && !keyword.isEmpty()) {
                                log.info("【ManualToolInvoker】检测到非遗项目查询，keyword: {}", keyword);
                                String result = searchHeritageItems(keyword);
                                if (!result.isEmpty()) {
                                        context.append("【数据库查询结果 - 非遗项目】\n")
                                                .append(result).append("\n\n");
                                }
                        }
                }

                // 活动查询
                if (lower.contains("活动") || lower.contains("展览") || lower.contains("展演")) {
                        log.info("【ManualToolInvoker】检测到活动查询");
                        String result = getOngoingActivities();
                        if (!result.isEmpty()) {
                                context.append("【数据库查询结果 - 活动】\n")
                                        .append(result).append("\n\n");
                        }
                }

                // 课程查询
                if (lower.contains("课程") || lower.contains("培训") || lower.contains("学习")) {
                        String keyword = extractKeywordBefore(userMessage, new String[]{"课程", "培训", "学习"});
                        if (keyword != null && !keyword.isEmpty()) {
                                log.info("【ManualToolInvoker】检测到课程查询，keyword: {}", keyword);
                                String result = searchCourses(keyword);
                                if (!result.isEmpty()) {
                                        context.append("【数据库查询结果 - 课程】\n")
                                                .append(result).append("\n\n");
                                }
                        }
                }

                // 商品查询
                if (lower.contains("商品") || lower.contains("手办") || lower.contains("购买")) {
                        String keyword = extractKeywordBefore(userMessage, new String[]{"商品", "手办", "购买"});
                        if (keyword != null && !keyword.isEmpty()) {
                                log.info("【ManualToolInvoker】检测到商品查询，keyword: {}", keyword);
                                String result = searchProducts(keyword);
                                if (!result.isEmpty()) {
                                        context.append("【数据库查询结果 - 商品】\n")
                                                .append(result).append("\n\n");
                                }
                        }
                }

                log.info("【ManualToolInvoker】查询完成，触发查询: {}，上下文长度: {}",
                        context.length() > 0 ? "是" : "否", context.length());
                if (context.length() > 0) {
                        log.info("【ManualToolInvoker】上下文预览: {}",
                                context.substring(0, Math.min(300, context.length())));
                }

                return context.toString();
        }

        // ===== 底层工具方法 =====

        public String searchHeritageItems(String keyword) {
                try {
                        List<HeritageItemDetailResponseDTO> items = heritageItemService.searchItems(keyword, 5);
                        if (items.isEmpty()) return "";
                        log.info("【ManualToolInvoker】searchHeritageItems({}) 返回 {} 条", keyword, items.size());
                        return JSON.toJSONString(items);
                } catch (Exception e) {
                        log.error("【ManualToolInvoker】搜索非遗项目失败: {}", e.getMessage(), e);
                        return "";
                }
        }

        public String searchInheritors(String keyword) {
                try {
                        List<InheritorResponseDTO> inheritors = inheritorService.searchByKeyword(keyword, 5);
                        if (inheritors.isEmpty()) return "";
                        log.info("【ManualToolInvoker】searchInheritors({}) 返回 {} 条", keyword, inheritors.size());
                        return JSON.toJSONString(inheritors);
                } catch (Exception e) {
                        log.error("【ManualToolInvoker】搜索传承人失败: {}", e.getMessage(), e);
                        return "";
                }
        }

        public String getOngoingActivities() {
                try {
                        List<ActivityResponseDTO> activities = activityService.getOngoingActivities();
                        if (activities.isEmpty()) return "";
                        log.info("【ManualToolInvoker】getOngoingActivities() 返回 {} 条", activities.size());
                        return JSON.toJSONString(activities);
                } catch (Exception e) {
                        log.error("【ManualToolInvoker】查询活动失败: {}", e.getMessage(), e);
                        return "";
                }
        }

        public String searchCourses(String keyword) {
                try {
                        List<CourseResponseDTO> courses = courseService.searchByKeyword(keyword, 5);
                        if (courses.isEmpty()) return "";
                        log.info("【ManualToolInvoker】searchCourses({}) 返回 {} 条", keyword, courses.size());
                        return JSON.toJSONString(courses);
                } catch (Exception e) {
                        log.error("【ManualToolInvoker】搜索课程失败: {}", e.getMessage(), e);
                        return "";
                }
        }

        /** 推荐意图专用：查全部课程（不限关键词） */
        public String searchCoursesRecommend() {
                try {
                        List<Course> courses = courseMapper.selectList(
                                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Course>()
                                        .orderByDesc(Course::getCreateTime).last("LIMIT 20"));
                        if (courses.isEmpty()) return "";
                        List<CourseResponseDTO> dtos = courses.stream()
                                .map(c -> {
                                        CourseResponseDTO dto = new CourseResponseDTO();
                                        dto.setId(c.getId());
                                        dto.setTitle(c.getTitle());
                                        return dto;
                                })
                                .toList();
                        log.info("【ManualToolInvoker】searchCoursesRecommend() 返回 {} 条", dtos.size());
                        return JSON.toJSONString(dtos);
                } catch (Exception e) {
                        log.error("【ManualToolInvoker】推荐查询课程失败: {}", e.getMessage(), e);
                        return "";
                }
        }

        /** 推荐意图专用：查全部非遗项目（不限关键词） */
        public String searchHeritageItemsRecommend() {
                try {
                        List<HeritageItem> items = heritageItemMapper.selectList(
                                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<HeritageItem>()
                                        .orderByDesc(HeritageItem::getCreateTime).last("LIMIT 20"));
                        if (items.isEmpty()) return "";
                        List<HeritageItemDetailResponseDTO> dtos = items.stream()
                                .map(i -> {
                                        HeritageItemDetailResponseDTO dto = new HeritageItemDetailResponseDTO();
                                        dto.setId(i.getId());
                                        dto.setTitle(i.getTitle());
                                        dto.setCategory(i.getCategory());
                                        dto.setDescription(i.getDescription());
                                        return dto;
                                })
                                .toList();
                        log.info("【ManualToolInvoker】searchHeritageItemsRecommend() 返回 {} 条", dtos.size());
                        return JSON.toJSONString(dtos);
                } catch (Exception e) {
                        log.error("【ManualToolInvoker】推荐查询非遗项目失败: {}", e.getMessage(), e);
                        return "";
                }
        }

        /** 推荐意图专用：查全部传承人（不限关键词） */
        public String searchInheritorsRecommend() {
                try {
                        List<Inheritor> inheritors = inheritorMapper.selectList(
                                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Inheritor>()
                                        .orderByDesc(Inheritor::getCreateTime).last("LIMIT 20"));
                        if (inheritors.isEmpty()) return "";
                        List<InheritorResponseDTO> dtos = inheritors.stream()
                                .map(i -> {
                                        InheritorResponseDTO dto = new InheritorResponseDTO();
                                        dto.setId(i.getId());
                                        dto.setName(i.getName());
                                        dto.setTitle(i.getTitle());
                                        return dto;
                                })
                                .toList();
                        log.info("【ManualToolInvoker】searchInheritorsRecommend() 返回 {} 条", dtos.size());
                        return JSON.toJSONString(dtos);
                } catch (Exception e) {
                        log.error("【ManualToolInvoker】推荐查询传承人失败: {}", e.getMessage(), e);
                        return "";
                }
        }

        public String searchProducts(String keyword) {
                try {
                        List<ShopProductListResponseDTO> products = shopProductService.searchByKeyword(keyword, 5);
                        if (products.isEmpty()) return "";
                        log.info("【ManualToolInvoker】searchProducts({}) 返回 {} 条", keyword, products.size());
                        return JSON.toJSONString(products);
                } catch (Exception e) {
                        log.error("【ManualToolInvoker】搜索商品失败: {}", e.getMessage(), e);
                        return "";
                }
        }

        /**
         * 从用户消息中提取关键词（anchor 前面的文字）
         */
        private String extractKeywordBefore(String message, String[] anchors) {
                for (String anchor : anchors) {
                        int idx = message.indexOf(anchor);
                        if (idx > 0) {
                                int start = Math.max(0, idx - 6);
                                String raw = message.substring(start, idx).trim();
                                raw = raw.replaceAll("[的找查有没有]", "").trim();
                                if (!raw.isEmpty()) return raw;
                        }
                }
                return null;
        }
}
