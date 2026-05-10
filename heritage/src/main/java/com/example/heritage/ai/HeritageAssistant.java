package com.example.heritage.ai;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import reactor.core.publisher.Flux;

/**
 * LangChain4j AI 助手接口
 *
 * 注意：没有 @AiService 注解！
 * 实际的 bean 实例在 AiModelConfig 中通过 AiServices.builder() 手动创建。
 * 已注册 HeritageTools 作为原生工具（qwen3.6-flash tool calling）。
 */
public interface HeritageAssistant {

        @SystemMessage(PromptManage.HERITAGE_ASSISTANT_PROMPT)
        String chat(@UserMessage String userMessage);

        @SystemMessage(PromptManage.HERITAGE_ASSISTANT_PROMPT)
        Flux<String> chatStream(@UserMessage String userMessage);
}
