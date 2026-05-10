package com.example.heritage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.heritage.entity.AiChatMessage;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI聊天消息Mapper
 * @author system
 */
@Mapper
public interface AiChatMessageMapper extends BaseMapper<AiChatMessage> {
}