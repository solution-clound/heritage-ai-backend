package com.example.heritage.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("user_preference")
public class UserPreference {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    // 喜欢的非遗类型（如：传统技艺、传统美术、传统舞蹈等）
    private String heritageType;

    // 喜欢的技艺（如：苏绣、蜀绣、景德镇瓷器等）
    private String favoriteSkill;

    // 想去的场馆（如：故宫博物院、苏州博物馆等）
    private String venue;

    // 位置偏好（城市+区县）
    private String location;

    // 会话ID（关联AI聊天会话）
    private String sessionId;

    // 创建时间
    private LocalDateTime createTime;

    // 更新时间
    private LocalDateTime updateTime;
}
