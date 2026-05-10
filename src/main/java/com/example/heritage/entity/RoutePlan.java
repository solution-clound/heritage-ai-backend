package com.example.heritage.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@TableName("route_plan")
@Data
public class RoutePlan {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String sessionId;
    private String city;
    private String theme;
    private String venuesJson;
    private String tipsJson;
    private Long totalDistance;
    private Long totalDuration;
    private String totalDistanceText;
    private String totalDurationText;
    private String userMessage;
    private LocalDateTime createdAt;
}
