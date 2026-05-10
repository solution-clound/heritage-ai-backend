package com.example.heritage.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 高德地图路径规划工具
 * 调用高德 Web Service API 获取真实驾车/步行路线
 */
@Slf4j
@Component
public class AmapRouteService {

    @Value("${gaode.key:}")
    private String amapKey;

    private static final String DRIVING_URL = "https://restapi.amap.com/v3/direction/driving";
    private static final String WALKING_URL = "https://restapi.amap.com/v3/direction/walking";
    private static final String TRANSIT_URL = "https://restapi.amap.com/v3/direction/transit/integrated";

    /**
     * 驾车路径规划
     *
     * @param originLng 起点经度
     * @param originLat 起点纬度
     * @param destLng   终点经度
     * @param destLat   终点纬度
     * @return 路线信息（距离/秒、时长/秒、 polyline）
     */
    public RouteResult drivingRoute(double originLng, double originLat,
                                     double destLng, double destLat) {
        return drivingRoute(originLng, originLat, destLng, destLat, null);
    }

    /**
     * 驾车路径规划（可选策略）
     *
     * @param strategy 策略: 0=不走高速最快, 1=距离最短, 2=不走高速, 5=仅高速
     */
    public RouteResult drivingRoute(double originLng, double originLat,
                                     double destLng, double destLat,
                                     Integer strategy) {
        if (amapKey == null || amapKey.isBlank()) {
            log.warn("【高德路径】未配置 gaode.key，跳过路径规划");
            return null;
        }

        String origin = originLng + "," + originLat;
        String dest = destLng + "," + destLat;

        StringBuilder urlBuilder = new StringBuilder(DRIVING_URL);
        urlBuilder.append("?key=").append(amapKey);
        urlBuilder.append("&origin=").append(origin);
        urlBuilder.append("&destination=").append(dest);
        urlBuilder.append("&extensions=all");
        urlBuilder.append("&output=json");
        if (strategy != null) {
            urlBuilder.append("&strategy=").append(strategy);
        }

        try {
            String json = httpGet(urlBuilder.toString());
            return parseDrivingResponse(json);
        } catch (Exception e) {
            log.error("【高德路径】驾车规划失败: {}→{}", origin, dest, e);
            return null;
        }
    }

    /**
     * 步行路径规划
     */
    public RouteResult walkingRoute(double originLng, double originLat,
                                     double destLng, double destLat) {
        if (amapKey == null || amapKey.isBlank()) return null;

        String origin = originLng + "," + originLat;
        String dest = destLng + "," + destLat;

        String urlStr = WALKING_URL
                + "?key=" + amapKey
                + "&origin=" + origin
                + "&destination=" + dest
                + "&extensions=all&output=json";

        try {
            String json = httpGet(urlStr);
            return parseWalkingResponse(json);
        } catch (Exception e) {
            log.error("【高德路径】步行规划失败: {}→{}", origin, dest, e);
            return null;
        }
    }

    /**
     * 批量计算多段路线（首尾相连：A→B, B→C, C→D...）
     *
     * @param points 经纬度列表 [{"lng":113.4,"lat":23.1}, ...]
     * @return 每段路线的结果列表
     */
    public List<RouteResult> batchDrivingRoute(List<double[]> points) {
        List<RouteResult> results = new ArrayList<>();
        if (points == null || points.size() < 2) return results;

        for (int i = 0; i < points.size() - 1; i++) {
            double[] from = points.get(i);
            double[] to = points.get(i + 1);
            RouteResult r = drivingRoute(from[0], from[1], to[0], to[1]);
            results.add(r);

            // 限流：高德 QPS 上限约 50/s，保险起见每次间隔 100ms
            try { Thread.sleep(100); } catch (InterruptedException ignored) {}
        }
        return results;
    }

    // ==================== 响应解析 ====================

    private RouteResult parseDrivingResponse(String json) {
        try {
            if (json == null || !json.contains("\"status\":\"1\"")) {
                log.warn("【高德路径】驾车规划返回失败");
                return null;
            }

            // 提取 route 节点
            int routeStart = json.indexOf("\"route\":{");
            if (routeStart == -1) return null;

            // 提取 origin, destination
            String origin = extractString(json, "origin");
            String destination = extractString(json, "destination");

            // 提取第一个路线（最优路线）
            int pathStart = json.indexOf("\"paths\":[{", routeStart);
            if (pathStart == -1) return null;

            // 提取 distance（米）和 duration（秒）
            long distance = extractLong(json, "distance", pathStart);
            long duration = extractLong(json, "duration", pathStart);

            // 提取 polyline
            String polyline = extractString(json, "polyline", pathStart);

            // 提取 tolls（收费，元）
            int tollsIdx = json.indexOf("\"tolls\":", pathStart);
            double tolls = 0;
            if (tollsIdx > 0 && tollsIdx < pathStart + 2000) {
                int valStart = tollsIdx + 8;
                int valEnd = json.indexOf(",", valStart);
                if (valEnd == -1) valEnd = json.indexOf("}", valStart);
                if (valEnd > valStart) {
                    tolls = Double.parseDouble(json.substring(valStart, valEnd).trim());
                }
            }

            // 提取 steps（路段详情）
            List<RouteStep> steps = parseSteps(json, pathStart);

            RouteResult result = new RouteResult();
            result.distance = distance;      // 米
            result.duration = duration;      // 秒
            result.polyline = polyline;
            result.tolls = tolls;
            result.origin = origin;
            result.destination = destination;
            result.steps = steps;

            log.info("【高德路径】驾车规划成功: {}→{} 距离={}m 时长={}s 收费={}元",
                    origin, destination, distance, duration, tolls);
            return result;

        } catch (Exception e) {
            log.error("【高德路径】解析驾车响应失败", e);
            return null;
        }
    }

    private RouteResult parseWalkingResponse(String json) {
        try {
            if (json == null || !json.contains("\"status\":\"1\"")) return null;

            int pathStart = json.indexOf("\"paths\":[{");
            if (pathStart == -1) return null;

            long distance = extractLong(json, "distance", pathStart);
            long duration = extractLong(json, "duration", pathStart);
            String polyline = extractString(json, "polyline", pathStart);

            RouteResult result = new RouteResult();
            result.distance = distance;
            result.duration = duration;
            result.polyline = polyline;
            return result;
        } catch (Exception e) {
            log.error("【高德路径】解析步行响应失败", e);
            return null;
        }
    }

    private List<RouteStep> parseSteps(String json, int fromIndex) {
        List<RouteStep> steps = new ArrayList<>();
        int stepsIdx = json.indexOf("\"steps\":[", fromIndex);
        if (stepsIdx == -1) return steps;

        // 简单逐个提取 instruction 和 road
        int cursor = stepsIdx;
        while (true) {
            int instrIdx = json.indexOf("\"instruction\":\"", cursor);
            if (instrIdx == -1 || instrIdx > stepsIdx + 50000) break;

            int instrEnd = json.indexOf("\"", instrIdx + 15);
            String instruction = json.substring(instrIdx + 15, instrEnd);

            long stepDistance = extractLong(json, "distance", instrIdx);
            long stepDuration = extractLong(json, "duration", instrIdx);

            steps.add(new RouteStep(instruction, stepDistance, stepDuration));
            cursor = instrEnd + 1;
            if (steps.size() >= 20) break;  // 最多取20步
        }
        return steps;
    }

    // ==================== 工具方法 ====================

    private String httpGet(String urlStr) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);

        BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line);
        }
        reader.close();
        return sb.toString();
    }

    private String extractString(String json, String key) {
        return extractString(json, key, 0);
    }

    private String extractString(String json, String key, int fromIndex) {
        String search = "\"" + key + "\":\"";
        int idx = json.indexOf(search, fromIndex);
        if (idx == -1) return null;
        int start = idx + search.length();
        int end = json.indexOf("\"", start);
        return json.substring(start, end);
    }

    private long extractLong(String json, String key, int fromIndex) {
        String search = "\"" + key + "\":";
        int idx = json.indexOf(search, fromIndex);
        if (idx == -1) return 0;
        int start = idx + search.length();
        int end = json.indexOf(",", start);
        if (end == -1) end = json.indexOf("}", start);
        if (end == -1) end = start + 10;
        try {
            return Long.parseLong(json.substring(start, end).trim().replace("\"", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ==================== 数据结构 ====================

    @lombok.Data
    public static class RouteResult {
        /** 总距离（米） */
        public long distance;
        /** 总时长（秒） */
        public long duration;
        /** 路线坐标串 */
        public String polyline;
        /** 收费金额（元） */
        public double tolls;
        /** 起点坐标 */
        public String origin;
        /** 终点坐标 */
        public String destination;
        /** 路段详情 */
        public List<RouteStep> steps = new ArrayList<>();

        /** 格式化的距离文本 */
        public String getDistanceText() {
            if (distance >= 1000) {
                return String.format("%.1f公里", distance / 1000.0);
            }
            return distance + "米";
        }

        /** 格式化的时长文本 */
        public String getDurationText() {
            long mins = duration / 60;
            if (mins >= 60) {
                return String.format("%d小时%d分钟", mins / 60, mins % 60);
            }
            return mins + "分钟";
        }
    }

    @lombok.Data
    @lombok.AllArgsConstructor
    public static class RouteStep {
        /** 路段描述 */
        public String instruction;
        /** 路段距离（米） */
        public long distance;
        /** 路段时长（秒） */
        public long duration;
    }
}
