package com.example.heritage.controller;

import com.example.heritage.common.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 高德地图 LBS 集成
 * 提供地理编码（地址 → 经纬度）和路径规划链接生成
 */
@Slf4j
@RestController
@RequestMapping("/api/gaode")
@RequiredArgsConstructor
public class GaodeController {

    @Value("${gaode.key:}")
    private String gaodeKey;

    private static final String GEOCODE_URL = "https://restapi.amap.com/v3/geocode/geo";

    /**
     * 地理编码：地址 → 经纬度
     *
     * GET /api/gaode/geocode?address=南海神庙
     */
    @GetMapping("/geocode")
    public Result<Map<String, Object>> geocode(@RequestParam String address) {
        if (address == null || address.isBlank()) {
            return Result.error("地址不能为空");
        }

        // 无 KEY 时返回友好提示
        if (gaodeKey == null || gaodeKey.isBlank()) {
            Map<String, Object> fallback = new HashMap<>();
            fallback.put("address", address);
            fallback.put("location", null);
            fallback.put("searchUrl", buildSearchUrl(address));
            fallback.put("note", "未配置高德KEY，使用网页搜索模式");
            return Result.success(fallback);
        }

        try {
            RestTemplate rt = new RestTemplate();
            String url = GEOCODE_URL + "?key=" + gaodeKey + "&address=" + address + "&city=广州";

            @SuppressWarnings("unchecked")
            Map<String, Object> response = rt.getForObject(url, Map.class);

            if (response == null) {
                return Result.error("地理编码失败");
            }

            String status = (String) response.get("status");
            if ("1".equals(status)) {
                @SuppressWarnings("unchecked")
                java.util.List<Map<String, String>> geocodes =
                    (java.util.List<Map<String, String>>) response.get("geocodes");
                if (geocodes != null && !geocodes.isEmpty()) {
                    Map<String, String> result = geocodes.get(0);
                    String location = result.get("location"); // 格式: "经度,纬度"

                    Map<String, Object> data = new HashMap<>();
                    data.put("address", result.get("province") + result.get("city") + result.get("district") + result.get("location"));
                    data.put("location", location);
                    data.put("province", result.get("province"));
                    data.put("city", result.get("city"));
                    data.put("district", result.get("district"));
                    data.put("navigationUrl", buildNavigationUrl(location, address));

                    return Result.success(data);
                }
            }

            log.warn("地理编码失败 address={}, response={}", address, response);
            Map<String, Object> fallback = new HashMap<>();
            fallback.put("address", address);
            fallback.put("location", null);
            fallback.put("searchUrl", buildSearchUrl(address));
            return Result.success(fallback);

        } catch (Exception e) {
            log.error("地理编码异常 address={}: {}", address, e.getMessage());
            Map<String, Object> fallback = new HashMap<>();
            fallback.put("address", address);
            fallback.put("location", null);
            fallback.put("searchUrl", buildSearchUrl(address));
            return Result.success(fallback);
        }
    }

    /**
     * 批量地理编码（一次处理多个地址）
     *
     * POST /api/gaode/geocode/batch
     * Body: ["南海神庙", "广州文化馆"]
     */
    @PostMapping("/geocode/batch")
    public Result<java.util.List<Map<String, Object>>> batchGeocode(
            @RequestBody java.util.List<String> addresses) {
        if (addresses == null || addresses.isEmpty()) {
            return Result.error("地址列表不能为空");
        }

        java.util.List<Map<String, Object>> results = new java.util.ArrayList<>();
        for (String address : addresses) {
            try {
                Result<Map<String, Object>> r = geocode(address);
                if (r.getData() != null) {
                    results.add(r.getData());
                }
            } catch (Exception e) {
                log.warn("批量编码跳过: {}", address);
            }
        }
        return Result.success(results);
    }

    /**
     * 从文本中提取地址（供前端调用）
     *
     * POST /api/gaode/extract-addresses
     * Body: { "text": "南海神庙在广州市黄埔区，海珠区新滘中路有广绣工坊" }
     */
    @PostMapping("/extract-addresses")
    public Result<java.util.List<Map<String, String>>> extractAddresses(
            @RequestBody Map<String, String> body) {
        String text = body.get("text");
        if (text == null || text.isBlank()) {
            return Result.success(java.util.Collections.emptyList());
        }

        java.util.List<String> addresses = new java.util.ArrayList<>();

        // 常见地址模式
        String[] patterns = {
            "[\\u4e00-\\u9fa5]{2,10}(?:区|街|路|巷|站|馆|庙|寺|园|中心)[^\\n，。！？,]{0,20}",
            "[\\u4e00-\\u9fa5]{2,8}区[\\u4e00-\\u9fa5]{2,20}",
            "(?:广州市|广州)[\\u4e00-\\u9fa5]{2,15}",
        };

        for (String p : patterns) {
            Pattern pattern = Pattern.compile(p);
            Matcher m = pattern.matcher(text);
            while (m.find()) {
                String addr = m.group().trim();
                if (addr.length() >= 4 && !addresses.contains(addr)) {
                    addresses.add(addr);
                }
            }
        }

        java.util.List<Map<String, String>> results = new java.util.ArrayList<>();
        for (String addr : addresses) {
            Map<String, String> item = new HashMap<>();
            item.put("address", addr);
            item.put("searchUrl", buildSearchUrl(addr));
            results.add(item);
        }

        return Result.success(results);
    }

    // ==================== 私有工具方法 ====================

    /**
     * 构建高德网页搜索 URL（不需要 KEY）
     */
    private String buildSearchUrl(String address) {
        try {
            return "https://www.amap.com/search?query=" + java.net.URLEncoder.encode(address, "UTF-8");
        } catch (Exception e) {
            return "https://www.amap.com/search?query=" + address;
        }
    }

    /**
     * 构建高德 App 导航链接
     */
    private String buildNavigationUrl(String location, String name) {
        if (location == null || location.isBlank()) {
            return buildSearchUrl(name);
        }
        try {
            String[] parts = location.split(",");
            String lon = parts[0];
            String lat = parts[1];
            return "https://uri.amap.com/navigation?to=" + lon + "," + lat + ",name="
                    + java.net.URLEncoder.encode(name, "UTF-8") + ",lon=" + lon + ",lat=" + lat + "&mode=car&callnative=1";
        } catch (Exception e) {
            return buildSearchUrl(name);
        }
    }
}
