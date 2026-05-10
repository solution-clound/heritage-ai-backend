package com.example.heritage.ai.config;

import com.example.heritage.ai.HeritageAssistant;
import com.example.heritage.ai.tools.HeritageTools;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class AiModelConfig {

        @Autowired
        private OpenAiChatModel chatLanguageModel;

        @Autowired
        private OpenAiStreamingChatModel openAiStreamingChatModel;

        @Autowired
        private EmbeddingModel embeddingModel;

        @Autowired
        private ContentRetriever contentRetriever;

        @Autowired
        private HeritageTools heritageTools;

        @Bean
        public ChatMemory chatMemory() {
                return MessageWindowChatMemory.builder()
                        .maxMessages(20)
                        .build();
        }

        @Bean
        public ChatMemoryProvider chatMemoryProvider() {
                return memoryId -> MessageWindowChatMemory.builder()
                        .id(memoryId)
                        .maxMessages(20)
                        .build();
        }

        /**
         * 手动创建 HeritageAssistant
         *
         * qwen3.6-flash 已支持稳定的 tool calling，
         * 将 HeritageTools 注册为原生工具，AI 可自主决定调用。
         */
        @Bean
        public HeritageAssistant heritageAssistant() {
                log.info("【AiModelConfig】开始创建 HeritageAssistant（tools 已注册）");

                ChatMemoryProvider memoryProvider = memoryId ->
                        MessageWindowChatMemory.builder()
                                .id(memoryId)
                                .maxMessages(20)
                                .build();

                HeritageAssistant assistant = AiServices.builder(HeritageAssistant.class)
                        .chatModel(chatLanguageModel)
                        .streamingChatModel(openAiStreamingChatModel)
                        .chatMemoryProvider(memoryProvider)
                        .contentRetriever(contentRetriever)
                        .tools(heritageTools)  // ← 注册原生工具
                        .build();

                log.info("【AiModelConfig】HeritageAssistant 创建完成（含 6 个工具）");
                return assistant;
        }
}
