package com.example.heritage.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("user_notification")
public class UserNotification {

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 通知类型：activity(活动推送) / heritage(非遗推荐) / system(系统通知) */
    private String type;

    /** 通知标题 */
    private String title;

    /** 通知内容 */
    private String content;

    /** 是否已读：0-未读 1-已读 */
    private Integer isRead;

    /** 点击跳转目标（如活动详情页URL） */
    private String targetUrl;

    /** 关联的业务ID（如活动ID） */
    private String targetId;

    /** 所属用户ID */
    private Long userId;

    /** 推送时间（定时任务执行时间） */
    private LocalDateTime pushTime;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
