-- 路线规划记录表
CREATE TABLE IF NOT EXISTS `route_plan` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT DEFAULT NULL COMMENT '用户ID（未登录为null）',
  `session_id` VARCHAR(64) DEFAULT NULL COMMENT 'AI对话会话ID',
  `city` VARCHAR(32) DEFAULT NULL COMMENT '城市',
  `theme` VARCHAR(128) DEFAULT NULL COMMENT '路线主题',
  `venues_json` TEXT COMMENT '场馆列表JSON',
  `tips_json` TEXT COMMENT '提示列表JSON',
  `total_distance` BIGINT DEFAULT NULL COMMENT '总距离（米）',
  `total_duration` BIGINT DEFAULT NULL COMMENT '总时长（秒）',
  `total_distance_text` VARCHAR(32) DEFAULT NULL,
  `total_duration_text` VARCHAR(32) DEFAULT NULL,
  `user_message` VARCHAR(512) DEFAULT NULL COMMENT '用户原始请求',
  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_session_id` (`session_id`),
  KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='路线规划记录';
