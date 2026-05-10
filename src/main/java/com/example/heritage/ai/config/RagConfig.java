package com.example.heritage.ai.config;

import dev.langchain4j.community.store.embedding.redis.RedisEmbeddingStore;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.loader.ClassPathDocumentLoader;
import dev.langchain4j.data.document.parser.apache.pdfbox.ApachePdfBoxDocumentParser;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * RAG 配置类
 * - 使用 RedisEmbeddingStore 持久化向量
 * - 启动时 SCARD 检测是否已有数据，跳过重复 embedding
 * - 检索时 0.65 分阈值过滤 + [知识片段N] 编号引用
 */
@Slf4j
@Configuration
public class RagConfig {

    @Value("${langchain4j.community.redis.host:localhost}")
    private String redisHost;

    @Value("${langchain4j.community.redis.port:6380}")
    private int redisPort;

    @Value("${langchain4j.community.redis.dimension:1024}")
    private int embeddingDimension;

    @Value("${langchain4j.community.redis.index-name:heritage:vector:index}")
    private String indexName;

    @Value("${langchain4j.community.redis.prefix:heritage:vector:}")
    private String prefix;

    @Autowired
    private EmbeddingModel embeddingModel;

    private static volatile RedisEmbeddingStore embeddingStoreHolder;
    private static volatile redis.clients.jedis.JedisPooled jedisPooledHolder;

    private static final double MIN_SCORE = 0.65;
    private static final int MAX_RESULTS = 3;
    private static final int MAX_CHUNK_CHARS = 800;

    @PostConstruct
    public void initEmbeddingStore() {
        try {
            redis.clients.jedis.JedisPooled jedis =
                    new redis.clients.jedis.JedisPooled(redisHost, redisPort);
            jedisPooledHolder = jedis;

            long existing = jedis.scard(prefix);
            log.info("【RAG】Redis 6380 已有 {} 条向量", existing);

            if (existing > 0) {
                log.info("【RAG】跳过 PDF 向量化（已有数据）");
                embeddingStoreHolder = RedisEmbeddingStore.builder()
                        .host(redisHost).port(redisPort)
                        .dimension(embeddingDimension)
                        .indexName(indexName).prefix(prefix)
                        .build();
                return;
            }

            log.info("【RAG】Redis 为空，开始 PDF 向量化...");
            embeddingStoreHolder = RedisEmbeddingStore.builder()
                    .host(redisHost).port(redisPort)
                    .dimension(embeddingDimension)
                    .indexName(indexName).prefix(prefix)
                    .build();
            doEmbedding();

        } catch (Exception e) {
            log.error("【RAG】Redis 初始化失败：{}", e.getMessage(), e);
        }
    }

    private void doEmbedding() {
        try {
            List<Document> docs = ClassPathDocumentLoader.loadDocuments(
                    "content", new ApachePdfBoxDocumentParser());
            if (docs == null || docs.isEmpty()) {
                log.warn("【RAG】content/ 目录下未找到文档");
                return;
            }
            log.info("【RAG】加载到 {} 个文档", docs.size());

            DocumentSplitter splitter = DocumentSplitters.recursive(500, 100);
            List<TextSegment> allChunks = new ArrayList<>();
            for (Document doc : docs) {
                allChunks.addAll(splitter.split(doc));
            }
            log.info("【RAG】共 {} 个 chunks，开始向量化", allChunks.size());

            int stored = 0;
            int batchSize = 10;
            for (int i = 0; i < allChunks.size(); i += batchSize) {
                int end = Math.min(i + batchSize, allChunks.size());
                List<TextSegment> batch = allChunks.subList(i, end);
                List<Embedding> embeddings = embeddingModel.embedAll(batch).content();
                for (int j = 0; j < batch.size(); j++) {
                    embeddingStoreHolder.add(embeddings.get(j), batch.get(j));
                    stored++;
                }
                log.info("【RAG】已存储 {}/{}", stored, allChunks.size());
            }
            log.info("【RAG】向量化完成，共 {} 条写入 Redis", stored);
        } catch (Exception e) {
            log.error("【RAG】PDF 向量化失败：{}", e.getMessage(), e);
        }
    }

    @Bean
    public EmbeddingStore<TextSegment> embeddingStore() {
        return embeddingStoreHolder;
    }

    @Bean
    public ContentRetriever contentRetriever() {
        EmbeddingStore<TextSegment> store = embeddingStoreHolder;
        EmbeddingModel model = embeddingModel;

        return query -> {
            if (store == null) {
                log.warn("【RAG】EmbeddingStore 为空，跳过检索");
                return List.of();
            }

            String queryText = query.text();
            if (queryText == null || queryText.isBlank()) {
                return List.of();
            }

            log.info("【RAG】检索 query: {}", queryText);
            Embedding queryEmbedding = model.embed(queryText).content();
            EmbeddingSearchResult<TextSegment> result = store.search(
                    EmbeddingSearchRequest.builder()
                            .queryEmbedding(queryEmbedding)
                            .maxResults(10)
                            .build());

            List<Content> contents = new ArrayList<>();
            int idx = 1;
            for (EmbeddingMatch<TextSegment> match : result.matches()) {
                if (match.score() < MIN_SCORE) continue;

                String text = match.embedded().text();
                if (text.length() > MAX_CHUNK_CHARS) {
                    text = text.substring(0, MAX_CHUNK_CHARS) + "...(已截断)";
                }
                TextSegment labeled = TextSegment.from("[知识片段" + idx + "] " + text,
                        match.embedded().metadata());
                contents.add(Content.from(labeled));
                if (contents.size() >= MAX_RESULTS) break;
                idx++;
            }

            log.info("【RAG】检索完成：原始 {} 条，过滤后 {} 条",
                    result.matches().size(), contents.size());
            return contents;
        };
    }

    @PreDestroy
    public void cleanup() {
        try {
            if (jedisPooledHolder != null) jedisPooledHolder.close();
        } catch (Exception e) {
            log.debug("关闭 Redis 连接异常：{}", e.getMessage());
        }
    }
}
