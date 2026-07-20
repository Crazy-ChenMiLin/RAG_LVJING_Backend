package com.tongji.llm.searchService;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.tongji.common.exception.BusinessException;
import com.tongji.common.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * RAG BM25 关键词召回服务：查询 RAG chunk 索引中的 content 字段。
 */
@Service
@RequiredArgsConstructor
public class RagBm25RetrievalService {
    private static final int FETCH_MULTIPLIER = 3;
    private static final int MAX_FETCH_SIZE = 50;

    private final ElasticsearchClient es;

    @Value("${spring.ai.vectorstore.elasticsearch.index-name:rag-lvjing-index}")
    private String indexName;

    public List<Document> search(String documentId, String query, int topK) {
        if (!StringUtils.hasText(query) || topK <= 0) {
            return List.of();
        }
        if (!StringUtils.hasText(indexName)) {
            throw new BusinessException(ErrorCode.RAG_RETRIEVAL_FAILED, "未配置知识索引名称");
        }

        try {
            int fetchSize = Math.min(Math.max(topK * FETCH_MULTIPLIER, topK), MAX_FETCH_SIZE);
            var response = es.search(s -> s
                            .index(indexName)
                            .size(fetchSize)
                            .query(q -> q.bool(b -> {
                                b.must(m -> m.match(mm -> mm
                                        .field("content")
                                        .query(query)));
                                if (StringUtils.hasText(documentId)) {
                                    b.filter(f -> f.term(t -> t
                                            .field("metadata.documentId")
                                            .value(v -> v.stringValue(documentId))));
                                }
                                return b;
                            })),
                    Map.class);
            if (response.hits() == null || response.hits().hits() == null) {
                return List.of();
            }
            return response.hits().hits().stream()
                    .map(this::toDocument)
                    .filter(document -> StringUtils.hasText(document.getText()))
                    .toList();
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.RAG_RETRIEVAL_FAILED, "关键词知识检索暂时不可用");
        }
    }

    @SuppressWarnings("unchecked")
    private Document toDocument(Hit<Map> hit) {
        Map source = hit.source();
        if (source == null) {
            return new Document("");
        }
        String content = stringValue(source.get("content"));
        Map<String, Object> metadata = new HashMap<>();
        Object metadataValue = source.get("metadata");
        if (metadataValue instanceof Map<?, ?> sourceMetadata) {
            sourceMetadata.forEach((key, value) -> {
                if (key != null) {
                    metadata.put(String.valueOf(key), value);
                }
            });
        }
        metadata.put("bm25Score", hit.score());
        return Document.builder()
                .text(content)
                .metadata(metadata)
                .score(hit.score())
                .build();
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
