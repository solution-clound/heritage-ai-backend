package com.example.heritage.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * 意图识别器
 *
 * 职责：从用户消息中识别意图和城市关键词
 * 路由规则（按优先级）：
 * 1. 路径规划 → 调路径规划服务
 * 2. 查数据库 → 调工具（活动/课程/传承人/商品）
 * 3. 查 RAG 知识库 → 广州 + 非遗项目类问题
 * 4. 直接回答 → 寒暄/通用知识/非广州问题
 */
@Slf4j
@Component
public class IntentRecognizer {

    // ==================== 词库分类（正则匹配）====================

    /** 路线规划意图词库 */
    private static final Set<String> ROUTE_WORDS = Set.of(
            "玩", "旅游", "路线", "行程", "安排",
            "一日游", "两天一夜", "三天两夜",
            "打卡", "逛", "周末去", "去哪儿", "周末游",
            "游玩", "旅行", "出游"
    );

    /** 活动查询词库 */
    private static final Set<String> ACTIVITY_WORDS = Set.of(
            "活动", "赛事", "展览", "演出", "节日",
            "正在进行", "最近活动", "有什么活动"
    );

    /** 课程查询词库 */
    private static final Set<String> COURSE_WORDS = Set.of(
            "课程", "培训", "学习", "教学", "体验课",
            "workshop", "培训班", "课程表"
    );

    /** 传承人/大师查询词库 */
    private static final Set<String> INHERITOR_WORDS = Set.of(
            "传承人", "大师", "匠人", "艺人",
            "代表性传承人", "非遗传承人"
    );

    /** 商品查询词库 */
    private static final Set<String> PRODUCT_WORDS = Set.of(
            "商品", "想买", "购买", "手办", "纪念品",
            "周边", "伴手礼", "文创"
    );

    /** 非遗项目查询词库（RAG 知识库用） */
    private static final Set<String> HERITAGE_PROJECT_WORDS = Set.of(
            "非遗项目", "代表性项目", "非遗目录", "有哪些非遗",
            "项目列表", "非遗清单"
    );

    /** 闲聊寒暄词库 */
    private static final Set<String> CHAT_WORDS = Set.of(
            "你好", "hi", "hello", "嗨", "在吗", "在嘛",
            "再见", "拜拜", "晚安", "早上好", "下午好"
    );

    /** 通用知识词库（直接回答，不查库） */
    private static final Set<String> GENERAL_KNOWLEDGE_WORDS = Set.of(
            "是什么", "历史", "由来", "背景", "意义",
            "四大名绣", "有哪些", "多少种", "特点"
    );

    // ==================== 城市词库 ====================

    /** 支持的城市关键词 */
    private static final Set<String> SUPPORTED_CITIES = Set.of(
            "北京", "上海", "广州", "深圳", "成都", "杭州", "重庆", "武汉",
            "西安", "苏州", "天津", "南京", "长沙", "郑州", "东莞", "青岛",
            "沈阳", "宁波", "昆明", "大连", "厦门", "合肥", "佛山", "济南",
            "温州", "长春", "哈尔滨", "石家庄", "福州", "南昌", "贵阳",
            "太原", "南通", "烟台", "常州", "惠州", "嘉兴", "徐州", "泉州",
            "珠海", "中山", "保定", "兰州", "台州", "临沂", "潍坊", "洛阳"
    );

    /** 广州限定词（RAG 知识库限定） */
    private static final Pattern GUANGZHOU_PATTERN = Pattern.compile(".*广州.*");

    // ==================== 识别方法 ====================

    /**
     * 识别用户意图
     *
     * @param message 用户消息
     * @return 意图类型：route_plan / activity / course / inheritor / product / heritage_knowledge / chat / general
     */
    public String recognize(String message) {
        if (message == null || message.isBlank()) {
            return "unknown";
        }

        // 1️⃣ 路线规划
        if (isRouteIntent(message)) {
            return "route_plan";
        }
        // 2️⃣ 活动查询
        if (isActivityIntent(message)) {
            return "activity";
        }
        // 3️⃣ 课程查询
        if (isCourseIntent(message)) {
            return "course";
        }
        // 4️⃣ 传承人查询
        if (isInheritorIntent(message)) {
            return "inheritor";
        }
        // 5️⃣ 商品查询
        if (isProductIntent(message)) {
            return "product";
        }
        // 6️⃣ 非遗项目查询（需 RAG）
        if (isHeritageProjectIntent(message)) {
            return "heritage_knowledge";
        }
        // 7️⃣ 闲聊
        if (isChatIntent(message)) {
            return "chat";
        }
        // 8️⃣ 通用知识（直接回答）
        if (isGeneralKnowledgeIntent(message)) {
            return "general";
        }

        return "general";
    }

    /**
     * 判断是否需要查向量库（RAG）
     * 规则：消息涉及"广州" + 非遗项目类关键词
     */
    public boolean needVectorStore(String message) {
        if (message == null) return false;
        boolean hasGuangzhou = GUANGZHOU_PATTERN.matcher(message).matches();
        boolean hasHeritageProject = isHeritageProjectIntent(message);
        return hasGuangzhou && hasHeritageProject;
    }

    /**
     * 判断是否需要查数据库（工具）
     * 规则：activity / course / inheritor / product 其中之一
     */
    public boolean needDatabase(String message) {
        if (message == null) return false;
        String intent = recognize(message);
        return "activity".equals(intent) || "course".equals(intent)
                || "inheritor".equals(intent) || "product".equals(intent);
    }

    /**
     * 判断是否需要路径规划
     */
    public boolean needRoutePlan(String message) {
        if (message == null) return false;
        return "route_plan".equals(recognize(message));
    }

    /**
     * 从消息中提取城市关键词
     */
    public String extractCity(String message) {
        if (message == null) return null;
        for (String city : SUPPORTED_CITIES) {
            if (message.contains(city)) {
                return city;
            }
        }
        return null;
    }

    // ==================== 分类匹配（正则安全）====================

    private boolean isRouteIntent(String message) {
        return containsAny(message, ROUTE_WORDS);
    }

    private boolean isActivityIntent(String message) {
        return containsAny(message, ACTIVITY_WORDS);
    }

    private boolean isCourseIntent(String message) {
        return containsAny(message, COURSE_WORDS);
    }

    private boolean isInheritorIntent(String message) {
        return containsAny(message, INHERITOR_WORDS);
    }

    private boolean isProductIntent(String message) {
        return containsAny(message, PRODUCT_WORDS);
    }

    private boolean isHeritageProjectIntent(String message) {
        return containsAny(message, HERITAGE_PROJECT_WORDS);
    }

    private boolean isChatIntent(String message) {
        String lower = message.toLowerCase();
        return containsAny(lower, CHAT_WORDS);
    }

    private boolean isGeneralKnowledgeIntent(String message) {
        return containsAny(message, GENERAL_KNOWLEDGE_WORDS);
    }

    /**
     * 判断 message 是否包含 wordList 中的任意一个词（正则安全匹配）
     */
    private boolean containsAny(String message, Set<String> wordList) {
        for (String word : wordList) {
            // 使用 \\Q...\\E 转义特殊字符，防止正则注入
            Pattern p = Pattern.compile(".*" + Pattern.quote(word) + ".*");
            if (p.matcher(message).matches()) {
                return true;
            }
        }
        return false;
    }
}
