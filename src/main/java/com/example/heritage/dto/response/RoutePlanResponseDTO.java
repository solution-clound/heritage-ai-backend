package com.example.heritage.dto.response;

import lombok.Data;
import java.util.List;

/**
 * 路线规划响应DTO
 */
@Data
public class RoutePlanResponseDTO {
    
    private String city;
    private String theme;
    private List<VenueDTO> venues;
    private List<String> tips;
    
    /** 地图数据，用于前端渲染地图 */
    private MapData map;
    
    /** 路线总距离（米），来自高德API真实数据 */
    private Long totalDistance;
    /** 路线总时长（秒），来自高德API真实数据 */
    private Long totalDuration;
    /** 格式化的总距离文本，如 "15.2公里" */
    private String totalDistanceText;
    /** 格式化的总时长文本，如 "2小时30分钟" */
    private String totalDurationText;
    
    @Data
    public static class VenueDTO {
        
        private String name;
        private String address;
        private String experience;
        private String duration;
        private Integer order;
        private String transportation;
        
        /** 高德地图链接 */
        private String amapUrl;
        
        /** 导航链接（带起点终点） */
        private String navigationUrl;
        
        /** 经度 */
        private Double lng;
        
        /** 纬度 */
        private Double lat;
        
        /** 到下一站的真实驾车距离（米），来自高德API */
        private Long distanceToNext;
        /** 到下一站的真实驾车时长（秒），来自高德API */
        private Long durationToNext;
        /** 格式化的距离文本，如 "5.3公里" */
        private String distanceText;
        /** 格式化的时长文本，如 "15分钟" */
        private String durationText;
        /** 本段路线收费（元） */
        private Double tolls;
    }
    
    @Data
    public static class MapData {
        /** 中心点经度 */
        private Double centerLng;
        /** 中心点纬度 */
        private Double centerLat;
        /** 地图缩放级别 */
        private Integer zoom;
        
        /** 所有场馆点 */
        private List<VenueDTO> venues;
    }
}
