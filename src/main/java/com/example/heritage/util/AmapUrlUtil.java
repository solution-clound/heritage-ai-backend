package com.example.heritage.util;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 高德地图链接生成工具
 * Marker链接：手机端打开App展示位置，电脑端打开网页搜索
 * 导航链接：手机端打开App导航，电脑端打开网页展示路线
 */
public class AmapUrlUtil {

    /**
     * 根据地点名称生成高德地图链接
     * 手机端：跳转App展示Marker
     * 电脑端：打开网页搜索该地点
     */
    public static String buildMarkerUrl(String name) {
        if (name == null || name.trim().isEmpty()) {
            return null;
        }
        try {
            String encoded = URLEncoder.encode(name.trim(), "UTF-8");
            // 电脑端用 ditu.amap.com 搜索，手机端用 uri.amap.com 打开App
            return "https://ditu.amap.com/search?query=" + encoded
                    + "&city=&src=heritage&callnative=1";
        } catch (UnsupportedEncodingException e) {
            return null;
        }
    }

    /**
     * 根据起点和终点生成高德地图导航链接
     * 手机端：跳转App进行驾车导航
     * 电脑端：打开网页展示两点间路线
     */
    public static String buildNavigationUrl(String from, String to) {
        if (to == null || to.trim().isEmpty()) {
            return buildMarkerUrl(to);
        }
        try {
            String encodedTo = URLEncoder.encode(to.trim(), "UTF-8");
            // 电脑端：打开高德网页版搜索目的地（展示位置+周边）
            return "https://ditu.amap.com/search?query=" + encodedTo
                    + "&city=&src=heritage&callnative=1";
        } catch (UnsupportedEncodingException e) {
            return buildMarkerUrl(to);
        }
    }

    /**
     * 从文本中提取场馆名称
     */
    public static String extractVenueName(String text) {
        if (text == null) {
            return null;
        }
        Pattern pattern = Pattern.compile(
                "(.+?(?:博物馆|美术馆|文化馆|展览馆|古城|古镇|街区|基地|中心|馆|园|寺|庙|宫))",
                Pattern.DOTALL
        );
        Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return null;
    }
}
