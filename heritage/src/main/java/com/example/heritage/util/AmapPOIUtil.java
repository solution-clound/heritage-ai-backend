package com.example.heritage.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 高德地图 POI 搜索工具
 * 用于将场馆名称转换为真实经纬度坐标
 */
@Slf4j
@Component
public class AmapPOIUtil {

    // TODO: 替换为你申请的高德 Web API Key
    private static final String AMAP_KEY = "4a92370336ed84ff2d28089221d47390";

    private static final String POI_SEARCH_URL = "https://restapi.amap.com/v3/place/text";

    /** 本地缓存：避免相同场馆重复请求高德API */
    private static final Map<String, POIResult> POI_CACHE = new ConcurrentHashMap<>();

    /**
     * 根据场馆名称和城市搜索POI，返回第一个结果的坐标
     *
     * @param keyword 场馆名称
     * @param city    城市名
     * @return 坐标对象，包含 lat 和 lng，失败返回 null
     */
    public static POIResult searchPOI(String keyword, String city) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return null;
        }
        // 查缓存
        String cacheKey = (city != null ? city : "") + ":" + keyword.trim();
        if (POI_CACHE.containsKey(cacheKey)) {
            return POI_CACHE.get(cacheKey);
        }
        try {
            String cityParam = (city != null && !city.isEmpty()) ? city : "广州";
            String urlStr = POI_SEARCH_URL
                    + "?key=" + AMAP_KEY
                    + "&keywords=" + URLEncoder.encode(keyword, "UTF-8")
                    + "&city=" + URLEncoder.encode(cityParam, "UTF-8")
                    + "&citylimit=true"
                    + "&output=json"
                    + "&types="
                    + "&offset=1"
                    + "&page=1"
                    + "&extensions=all";

            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), "UTF-8")
            );
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            reader.close();

            String json = response.toString();
            log.debug("高德POI搜索返回: {}", json);

            return parsePOIResponse(json, keyword, cacheKey);

        } catch (Exception e) {
            log.error("POI搜索失败: keyword={}, city={}", keyword, city, e);
            return null;
        }
    }

    /**
     * 批量搜索多个场馆的坐标
     */
    public static Map<String, POIResult> batchSearchPOI(java.util.List<String> keywords, String city) {
        Map<String, POIResult> results = new HashMap<>();
        for (String keyword : keywords) {
            POIResult result = searchPOI(keyword, city);
            if (result != null) {
                results.put(keyword, result);
            }
            // 每次请求间隔300ms，避免超过QPS限制
            try {
                Thread.sleep(300);
            } catch (InterruptedException ignored) {
            }
        }
        return results;
    }

    private static POIResult parsePOIResponse(String json, String keyword, String cacheKey) {
        try {
            // 简单字符串解析，避免引入JSON库依赖
            // 格式: {"status":"1","info":"OK","regeocode":{"addressComponent":{"city":"..."}},"pois":[{"location":"lng,lat",...}]}

            if (!json.contains("\"status\":\"1\"") && !json.contains("\"status\":1")) {
                log.warn("POI搜索返回失败: {}", json);
                return null;
            }

            int locationIndex = json.indexOf("\"location\":\"");
            if (locationIndex == -1) {
                locationIndex = json.indexOf("\"location\":{\"coordsys\":\"amap\",\"x\":");
                if (locationIndex == -1) return null;
                // {"location":{"coordsys":"amap","x":113.123,"y":23.456}}
                int xStart = json.indexOf("\"x\":", locationIndex) + 4;
                int xEnd = json.indexOf(",", xStart);
                int yStart = json.indexOf("\"y\":", xEnd) + 4;
                int yEnd = json.indexOf("}", yStart);
                String lng = json.substring(xStart, xEnd).trim();
                String lat = json.substring(yStart, yEnd).trim();
                POIResult cached = new POIResult(Double.parseDouble(lng), Double.parseDouble(lat), keyword);
                if (cacheKey != null) POI_CACHE.put(cacheKey, cached);
                return cached;
            }

            int commaIndex = json.indexOf(",", locationIndex);
            int quoteIndex = json.indexOf("\"", locationIndex + 12);
            String location = json.substring(locationIndex + 11, commaIndex > 0 && commaIndex < quoteIndex ? commaIndex : quoteIndex);

            String[] parts = location.split(",");
            if (parts.length >= 2) {
                double lng = Double.parseDouble(parts[0].trim());
                double lat = Double.parseDouble(parts[1].trim());
                POIResult cached2 = new POIResult(lng, lat, keyword);
                if (cacheKey != null) POI_CACHE.put(cacheKey, cached2);
                return cached2;
            }
        } catch (Exception e) {
            log.error("解析POI响应失败: {}", json, e);
        }
        return null;
    }

    /**
     * POI搜索结果
     */
    public static class POIResult {
        /** 经度 */
        public double lng;
        /** 纬度 */
        public double lat;
        /** 对应的场馆名称 */
        public String name;
        /** 完整地址 */
        public String address;
        /** 电环 */
        public String tel;

        public POIResult(double lng, double lat, String name) {
            this.lng = lng;
            this.lat = lat;
            this.name = name;
        }

        public POIResult(double lng, double lat, String name, String address) {
            this.lng = lng;
            this.lat = lat;
            this.name = name;
            this.address = address;
        }

        public double getLng() { return lng; }
        public double getLat() { return lat; }
        public String getName() { return name; }
        public String getAddress() { return address; }
    }
}
