package com.example.heritage.controller;

import com.example.heritage.common.Result;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

import java.net.HttpURLConnection;
import java.net.URL;
import java.time.Duration;
import java.util.Scanner;

@RestController
@CrossOrigin
public class LocationController {

    private final StringRedisTemplate redisTemplate;

    public LocationController(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @GetMapping("/location/parse")
    @ResponseBody
    public String parseLocation(@RequestParam double lat, @RequestParam double lng) {
        try {
            String apiUrl = "https://api.map.baidu.com/geocoder?location=" + lat + "," + lng + "&output=json&ak=tXWj34A1uRPkwMGIEHW4Gccdn4zc90pv";
            URL url = new URL(apiUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(3000);

            Scanner scanner = new Scanner(conn.getInputStream(), "UTF-8");
            String response = scanner.useDelimiter("\\A").next();
            scanner.close();

            // 百度地图返回格式: {"result":{"addressComponent":{"province":"广东省","city":"广州市","district":"黄埔区"}}}
            int provinceStart = response.indexOf("\"province\":\"");
            int cityStart = response.indexOf("\"city\":\"");
            int districtStart = response.indexOf("\"district\":\"");

            String province = "", city = "", district = "";

            if (provinceStart != -1) {
                int provinceEnd = response.indexOf("\"", provinceStart + 11);
                province = response.substring(provinceStart + 11, provinceEnd);
            }
            if (cityStart != -1) {
                int cityEnd = response.indexOf("\"", cityStart + 8);
                city = response.substring(cityStart + 8, cityEnd);
            }
            if (districtStart != -1) {
                int districtEnd = response.indexOf("\"", districtStart + 12);
                district = response.substring(districtStart + 12, districtEnd);
            }

            if (!city.isEmpty()) {
                // 返回格式：省+市+区（去重）
                String result = city;
                if (!district.isEmpty() && !district.equals(city)) {
                    result = city + " " + district;
                }
                if (!province.isEmpty() && !province.equals(city) && !province.contains(city)) {
                    result = province + " " + result;
                }
                return result;
            }

            return "未知城市";
        } catch (Exception e) {
            try {
                // 降级处理：高德地图 API
                String apiUrl = "https://restapi.amap.com/v3/geocode/regeo?location=" + lng + "," + lat + "&key=4a92370336ed84ff2d28089221d47390";
                URL url = new URL(apiUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(3000);

                Scanner scanner = new Scanner(conn.getInputStream(), "UTF-8");
                String response = scanner.useDelimiter("\\A").next();
                scanner.close();

                // 高德返回格式: {"regeocode":{"addressComponent":{"province":"广东省","city":"广州市","district":"黄埔区"}}}
                int provinceStart = response.indexOf("\"province\":\"");
                int cityStart = response.indexOf("\"city\":\"");
                int districtStart = response.indexOf("\"district\":\"");

                String province = "", city = "", district = "";

                if (provinceStart != -1) {
                    int provinceEnd = response.indexOf("\"", provinceStart + 11);
                    province = response.substring(provinceStart + 11, provinceEnd);
                }
                if (cityStart != -1) {
                    int cityEnd = response.indexOf("\"", cityStart + 8);
                    city = response.substring(cityStart + 8, cityEnd);
                }
                if (districtStart != -1) {
                    int districtEnd = response.indexOf("\"", districtStart + 12);
                    district = response.substring(districtStart + 12, districtEnd);
                }

                if (!city.isEmpty()) {
                    String result = city;
                    if (!district.isEmpty() && !district.equals(city)) {
                        result = city + " " + district;
                    }
                    if (!province.isEmpty() && !province.equals(city) && !province.contains(city)) {
                        result = province + " " + result;
                    }
                    return result;
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
            return "定位失败";
        }
    }

    @GetMapping("/location/preference")
    public Result<Void> savePreference(@RequestParam String city, @RequestParam String memoryId) {
        try {
            String value = city + "|" + System.currentTimeMillis();
            redisTemplate.opsForValue().set("user:preference:" + memoryId, value, Duration.ofDays(30));
            return Result.success();
        } catch (Exception e) {
            return Result.error("保存失败");
        }
    }

    @GetMapping("/location/preference/{memoryId}")
    public Result<Map<String, Object>> getPreference(@PathVariable String memoryId) {
        Map<String, Object> result = new HashMap<>();
        String value = redisTemplate.opsForValue().get("user:preference:" + memoryId);
        if (value != null && value.contains("|")) {
            result.put("city", value.split("\\|")[0]);
            result.put("timestamp", Long.parseLong(value.split("\\|")[1]));
            return Result.success(result);
        }
        return Result.success(result);
    }

    @GetMapping("/location/{memoryId}")
    public Result<Map<String, Object>> getLocation(@PathVariable String memoryId) {
        Map<String, Object> result = new HashMap<>();
        String value = redisTemplate.opsForValue().get("user:preference:" + memoryId);
        if (value != null && value.contains("|")) {
            String[] parts = value.split("\\|");
            result.put("city", parts[0]);
            result.put("timestamp", Long.parseLong(parts[1]));
            result.put("time", new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new java.util.Date(Long.parseLong(parts[1]))));
        }
        return Result.success(result);
    }
}
