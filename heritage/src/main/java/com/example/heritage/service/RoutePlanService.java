package com.example.heritage.service;

import com.example.heritage.ai.LangChain4jAssistantService;
import com.example.heritage.dto.command.RoutePlanCommandDTO;
import com.example.heritage.dto.response.RoutePlanResponseDTO;
import com.example.heritage.util.AmapPOIUtil;
import com.example.heritage.util.AmapRouteService;
import com.example.heritage.util.AmapUrlUtil;
import com.example.heritage.entity.HeritageItem;
import com.example.heritage.mapper.HeritageItemMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.LinkedHashMap;

/**
 * 路线规划服务
 * 负责：意图识别 → 读取偏好 → AI生成结构化路线 → POI坐标转换 → 高德API真实距离 → 补充导航链接
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoutePlanService {

    private final UserBehaviorService behaviorService;
    private final LangChain4jAssistantService aiService;
    private final AmapRouteService amapRouteService;
    private final HeritageItemMapper heritageItemMapper;
    private final ObjectMapper objectMapper;

    private static final String[] ROUTE_KEYWORDS = {
            "玩", "旅游", "路线", "行程", "一日游", "两天一夜",
            "打卡", "逛", "周末去", "去哪儿", "安排", "tour", "route"
    };

    private static final String[] CITY_KEYWORDS = {
            "广州", "深圳", "佛山", "东莞", "中山", "珠海", "惠州",
            "北京", "上海", "杭州", "苏州", "南京", "成都", "西安"
    };

    public boolean isRoutePlanningIntent(String message) {
        if (message == null || message.trim().isEmpty()) return false;
        String lower = message.toLowerCase();
        for (String kw : ROUTE_KEYWORDS) {
            if (lower.contains(kw)) return true;
        }
        return false;
    }

    public String extractCity(String message) {
        if (message == null) return null;
        for (String city : CITY_KEYWORDS) {
            if (message.contains(city)) return city;
        }
        return null;
    }

    public RoutePlanResponseDTO planRoute(RoutePlanCommandDTO command) {
        String city = command.getCity();
        Long userId = getCurrentUserId();

        Map<String, Object> preference = new HashMap<>();
        if (userId != null) {
            preference = behaviorService.analyzePreferences(userId);
        }

        String prompt = buildRoutePrompt(city, preference, command.getPreferenceType());
        log.info("路线规划prompt: {}", prompt);

        String aiResponse = aiService.chatForRoute(prompt);

        RoutePlanResponseDTO route = parseAndEnrichRoute(aiResponse, city);

        saveRoute(route, userId, command.getUserMessage(), city);

        return route;
    }

    private String buildRoutePrompt(String city, Map<String, Object> preference, String preferenceType) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一个专业的非遗文旅路线规划专家，请根据用户需求规划城市非遗游览路线。\n\n");

        if (city != null && !city.isEmpty()) {
            sb.append("【用户所在城市】").append(city).append("\n");
        } else {
            sb.append("【重要】用户未提供城市，请根据用户提到的地点推断城市，或推荐热门城市广州。\n");
        }

        if (preference != null && !preference.isEmpty()) {
            sb.append("【用户历史偏好参考】（优先推荐相关类型）\n");
            if (preference.get("heritageType") != null) {
                sb.append("- 偏好非遗类型：").append(preference.get("heritageType")).append("\n");
            }
            if (preference.get("favoriteSkill") != null) {
                sb.append("- 偏好技艺：").append(preference.get("favoriteSkill")).append("\n");
            }
            if (preference.get("venue") != null) {
                sb.append("- 常去场馆类型：").append(preference.get("venue")).append("\n");
            }
        }

        if (preferenceType != null && !preferenceType.isEmpty()) {
            sb.append("【用户指定偏好】").append(preferenceType).append("\n");
        }

        sb.append("\n请为用户规划一条城市内非遗主题游览路线，路线应包含3-5个场馆。\n\n");
        sb.append("【重要】请先调用 searchHeritageItems 工具，分别用城市名（如“广州”）和区名（如“黄埔”）搜索，获取真实的场馆名称、地址后，再生成路线JSON。\n");
        sb.append("如果数据库查不到足够的场馆信息，请根据你的知识推荐，并在JSON中注明。\n\n");
        sb.append("请以以下JSON格式返回（只返回JSON，不要任何其他内容）：\n");
        sb.append("""
            {
              "city": "城市名",
              "theme": "路线主题，如：广府非遗一日游",
              "venues": [
                {
                  "name": "场馆/地点名称（尽量用标准名称，如：广东省非物质文化遗产馆）",
                  "address": "详细地址（尽量准确，如：广州市海珠区黄埔涌旁）",
                  "experience": "在这里可以体验/参观什么",
                  "duration": "建议时长，如：2小时",
                  "order": 1,
                  "transportation": "从上一站如何到达，如：地铁3号线至广州塔站B口，步行8分钟"
                }
              ],
              "tips": ["温馨提示1", "温馨提示2"]
            }
            """);
        return sb.toString();
    }

    private RoutePlanResponseDTO parseAndEnrichRoute(String aiResponse, String city) {
        RoutePlanResponseDTO route = new RoutePlanResponseDTO();
        route.setCity(city);

        try {
            String jsonStr = extractJson(aiResponse);
            if (jsonStr != null) {
                log.info("解析路线JSON: {}", jsonStr);
                RoutePlanResponseDTO parsed = objectMapper.readValue(jsonStr, RoutePlanResponseDTO.class);
                route = parsed;
                if (route.getCity() == null || route.getCity().isEmpty()) {
                    route.setCity(city);
                }
            }
        } catch (Exception e) {
            log.warn("解析路线JSON失败: {}", e.getMessage());
            route.setTheme("非遗主题游览路线");
            route.setVenues(List.of());
            route.setTips(List.of("路线生成失败，请稍后重试"));
        }

        enrichAmapUrlsAndDistance(route, city);
        return route;
    }

    private void enrichAmapUrlsAndDistance(RoutePlanResponseDTO route, String city) {
        if (route.getVenues() == null || route.getVenues().isEmpty()) return;

        // 查询坐标（DB优先，0延迟；仅POI时需要间隔）
        for (RoutePlanResponseDTO.VenueDTO venue : route.getVenues()) {
            enrichVenueCoords(venue, city);
        }

        // 构建导航链接
        String lastVenueFullName = null;
        for (RoutePlanResponseDTO.VenueDTO venue : route.getVenues()) {
            String markerUrl = AmapUrlUtil.buildMarkerUrl(venue.getName());
            venue.setAmapUrl(markerUrl);
            if (lastVenueFullName != null) {
                String navUrl = AmapUrlUtil.buildNavigationUrl(lastVenueFullName, venue.getName());
                String transport = venue.getTransportation() != null ? venue.getTransportation() : "";
                if (navUrl != null) {
                    venue.setNavigationUrl(navUrl);
                    venue.setTransportation(
                        transport + "\n🔗 <a href=\"" + navUrl + "\" target=\"_blank\" style=\"color:#1890ff;\">一键导航→</a>"
                    );
                }
            }
            lastVenueFullName = (city != null ? city : "") + venue.getName();
        }

        // 调用高德驾车路径规划API获取真实距离/时长
        try {
            List<double[]> coords = new ArrayList<>();
            for (RoutePlanResponseDTO.VenueDTO venue : route.getVenues()) {
                if (venue.getLng() != null && venue.getLat() != null) {
                    coords.add(new double[]{venue.getLng(), venue.getLat()});
                }
            }
            if (coords.size() >= 2) {
                List<AmapRouteService.RouteResult> routeResults = amapRouteService.batchDrivingRoute(coords);
                long totalDist = 0, totalDur = 0;
                for (int i = 0; i < routeResults.size(); i++) {
                    AmapRouteService.RouteResult rr = routeResults.get(i);
                    if (rr != null) {
                        RoutePlanResponseDTO.VenueDTO venue = route.getVenues().get(i + 1);
                        venue.setDistanceToNext(rr.getDistance());
                        venue.setDurationToNext(rr.getDuration());
                        venue.setDistanceText(rr.getDistanceText());
                        venue.setDurationText(rr.getDurationText());
                        venue.setTolls(rr.getTolls());
                        totalDist += rr.getDistance();
                        totalDur += rr.getDuration();
                    }
                }
                route.setTotalDistance(totalDist);
                route.setTotalDuration(totalDur);
                route.setTotalDistanceText(formatDistance(totalDist));
                route.setTotalDurationText(formatDuration(totalDur));
                log.info("【高德路径】路线总距离={}m, 总时长={}s", totalDist, totalDur);
            }
        } catch (Exception e) {
            log.error("【高德路径】驾车路径规划失败: {}", e.getMessage());
        }

        buildMapData(route);
    }

    private void enrichVenueCoords(RoutePlanResponseDTO.VenueDTO venue, String city) {
        try {
            // 1. 先从数据库查坐标（不走高德API，0延迟）
            List<HeritageItem> items = heritageItemMapper.searchByWord(venue.getName(), 5);
            for (HeritageItem item : items) {
                if (item.getLng() != null && item.getLat() != null) {
                    venue.setLng(item.getLng());
                    venue.setLat(item.getLat());
                    log.info("[DB坐标] {} -> ({}, {})", venue.getName(), item.getLng(), item.getLat());
                    return;
                }
            }
            // 2. 降级：从数据库按地址模糊查
            List<HeritageItem> byAddr = heritageItemMapper.searchByWord(
                venue.getAddress() != null ? venue.getAddress() : venue.getName(), 5);
            for (HeritageItem item : byAddr) {
                if (item.getLng() != null && item.getLat() != null) {
                    venue.setLng(item.getLng());
                    venue.setLat(item.getLat());
                    log.info("[DB坐标-地址] {} -> ({}, {})", venue.getName(), item.getLng(), item.getLat());
                    return;
                }
            }
            // 3. 最后才走高德POI
            String cleanCity = city;
            if (city != null && city.contains("市")) {
                cleanCity = city.substring(0, city.indexOf("市") + 1);
            }
            AmapPOIUtil.POIResult poi = AmapPOIUtil.searchPOI(venue.getName(), cleanCity);
            if (poi != null) {
                venue.setLng(poi.getLng());
                venue.setLat(poi.getLat());
                log.info("[POI坐标] {} -> ({}, {})", venue.getName(), poi.getLng(), poi.getLat());
            } else {
                log.warn("[坐标查询失败] {} - 数据库和POI均无结果", venue.getName());
            }
        } catch (Exception e) {
            log.error("POI坐标查询异常: {}", venue.getName(), e);
        }
    }

    private void saveRoute(RoutePlanResponseDTO route, Long userId, String userMessage, String city) {
        try {
            String effectiveCity = (city != null && !city.isEmpty()) ? city : "unknown";
            String dirPath = "files/routes/" + effectiveCity;
            java.io.File dir = new java.io.File(dirPath);
            if (!dir.exists()) dir.mkdirs();

            java.io.File file = new java.io.File(dir, System.currentTimeMillis() + ".json");

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("city", route.getCity());
            data.put("theme", route.getTheme());
            data.put("totalDistance", route.getTotalDistance());
            data.put("totalDuration", route.getTotalDuration());
            data.put("totalDistanceText", route.getTotalDistanceText());
            data.put("totalDurationText", route.getTotalDurationText());
            data.put("venues", route.getVenues());
            data.put("tips", route.getTips());
            data.put("userId", userId);
            data.put("userMessage", userMessage);
            data.put("createdAt", java.time.LocalDateTime.now().toString());

            objectMapper.writerWithDefaultPrettyPrinter().writeValue(file, data);
            log.info("路线规划已保存: {}", file.getAbsolutePath());
        } catch (Exception e) {
            log.error("保存路线规划失败: {}", e.getMessage());
        }
    }

    private void buildMapData(RoutePlanResponseDTO route) {
        if (route.getVenues() == null || route.getVenues().isEmpty()) return;
        double sumLng = 0, sumLat = 0;
        int count = 0;
        for (RoutePlanResponseDTO.VenueDTO venue : route.getVenues()) {
            if (venue.getLng() != null && venue.getLat() != null) {
                sumLng += venue.getLng();
                sumLat += venue.getLat();
                count++;
            }
        }
        RoutePlanResponseDTO.MapData mapData = new RoutePlanResponseDTO.MapData();
        if (count > 0) {
            mapData.setCenterLng(sumLng / count);
            mapData.setCenterLat(sumLat / count);
            mapData.setZoom(Math.max(10, 15 - count * 2));
        } else {
            mapData.setCenterLng(113.2644);
            mapData.setCenterLat(23.1180);
            mapData.setZoom(12);
        }
        mapData.setVenues(route.getVenues());
        route.setMap(mapData);
    }

    private String formatDistance(long meters) {
        return meters >= 1000 ? String.format("%.1f公里", meters / 1000.0) : meters + "米";
    }

    private String formatDuration(long seconds) {
        long mins = seconds / 60;
        return mins >= 60 ? String.format("%d小时%d分钟", mins / 60, mins % 60) : mins + "分钟";
    }

    private String extractJson(String text) {
        if (text == null) return null;
        int first = text.indexOf("{");
        int last = text.lastIndexOf("}");
        return (first != -1 && last != -1 && last > first) ? text.substring(first, last + 1) : null;
    }

    private Long getCurrentUserId() {
        try { return com.example.heritage.util.JwtTokenUtils.getCurrentUserId(); }
        catch (Exception e) { return null; }
    }
}
