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
@TableName("user_behavior")
public class UserBehavior {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    // 行为类型：view_heritage, view_inheritor, view_activity, view_course, view_product
    private String behaviorType;

    // 关联的ID（如非遗ID、传承人ID等）
    private String targetId;

    // 关联名称（如苏绣、某传承人名字等）
    private String targetName;

    // 额外信息（如分类、标签等）
    private String extraInfo;

    // 创建时间
    private LocalDateTime createTime;
}
