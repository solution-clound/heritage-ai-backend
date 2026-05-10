package com.example.heritage.ai.tools;

import com.example.heritage.dto.response.HeritageItemDetailResponseDTO;
import com.example.heritage.dto.response.InheritorResponseDTO;
import com.example.heritage.dto.response.ActivityResponseDTO;
import com.example.heritage.dto.response.CourseResponseDTO;
import com.example.heritage.dto.response.ShopProductListResponseDTO;
import com.example.heritage.service.ActivityService;
import com.example.heritage.service.CourseService;
import com.example.heritage.service.HeritageItemService;
import com.example.heritage.service.InheritorService;
import com.example.heritage.service.ShopProductService;
import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * LangChain4j 工具类 - 提供非遗助手可调用的工具函数
 * 这些工具会被 AI 模型调用来查询数据库中的真实数据
 */
@Slf4j
@Component
public class HeritageTools {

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

    /**
     * 搜索非遗项目
     *
     * @param keyword 搜索关键词（支持标题、描述等模糊搜索）
     * @return 匹配的非遗项目列表，最多返回10条
     */
    @Tool("搜索非遗项目 - 当用户询问有哪些非遗、XX非遗、查找XX时使用")
    public List<HeritageItemDetailResponseDTO> searchHeritageItems(String keyword) {
        log.info("Tool调用: searchHeritageItems, keyword={}", keyword);
        try {
            return heritageItemService.searchItems(keyword, 10);
        } catch (Exception e) {
            log.error("搜索非遗项目失败", e);
            return List.of();
        }
    }

    /**
     * 按类别查询非遗项目
     *
     * @param category 类别关键词（如"手工艺"、"刺绣"、"陶瓷"、"戏曲"等）
     * @return 匹配的非遗项目列表，最多返回10条
     */
    @Tool("按类别查询非遗项目 - 当用户询问某类非遗，如手工艺类、表演艺术、刺绣类时使用")
    public List<HeritageItemDetailResponseDTO> getHeritageItemsByCategory(String category) {
        log.info("Tool调用: getHeritageItemsByCategory, category={}", category);
        try {
            return heritageItemService.getByCategory(category, 10);
        } catch (Exception e) {
            log.error("按类别查询非遗项目失败", e);
            return List.of();
        }
    }

    /**
     * 搜索传承人
     *
     * @param keyword 搜索关键词（支持姓名、职称、地域等模糊搜索）
     * @return 匹配的传承人列表，最多返回10条
     */
    @Tool("搜索传承人 - 当用户询问XX传承人、有哪些大师、查找传承人时使用")
    public List<InheritorResponseDTO> searchInheritors(String keyword) {
        log.info("Tool调用: searchInheritors, keyword={}", keyword);
        try {
            return inheritorService.searchByKeyword(keyword, 10);
        } catch (Exception e) {
            log.error("搜索传承人失败", e);
            return List.of();
        }
    }

    /**
     * 查询正在进行的活动
     *
     * @return 正在进行的所有活动列表
     */
    @Tool("查询正在进行的活动 - 当用户询问有什么活动、最近的活动、正在进行的活动时使用")
    public List<ActivityResponseDTO> getOngoingActivities() {
        log.info("Tool调用: getOngoingActivities");
        try {
            return activityService.getOngoingActivities();
        } catch (Exception e) {
            log.error("查询正在进行活动失败", e);
            return List.of();
        }
    }

    /**
     * 搜索课程
     *
     * @param keyword 搜索关键词（支持课程标题、级别等模糊搜索）
     * @return 匹配的课程列表，最多返回10条
     */
    @Tool("搜索课程 - 当用户询问有什么课程、学习XX、课程推荐时使用")
    public List<CourseResponseDTO> searchCourses(String keyword) {
        log.info("Tool调用: searchCourses, keyword={}", keyword);
        try {
            return courseService.searchByKeyword(keyword, 10);
        } catch (Exception e) {
            log.error("搜索课程失败", e);
            return List.of();
        }
    }

    /**
     * 搜索商品
     *
     * @param keyword 搜索关键词（支持商品标题等模糊搜索）
     * @return 匹配的商品列表，最多返回10条
     */
    @Tool("搜索商品 - 当用户询问有什么商品、想买XX、商品推荐时使用")
    public List<ShopProductListResponseDTO> searchProducts(String keyword) {
        log.info("Tool调用: searchProducts, keyword={}", keyword);
        try {
            return shopProductService.searchByKeyword(keyword, 10);
        } catch (Exception e) {
            log.error("搜索商品失败", e);
            return List.of();
        }
    }
}
