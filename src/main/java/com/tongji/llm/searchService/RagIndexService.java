package com.tongji.llm.searchService;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.Conflicts;
import com.tongji.common.exception.BusinessException;
import com.tongji.common.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * RAG 索引构建服务：
 * - 将 PDF 切片写入 Elasticsearch VectorStore
 * - 通过 delete-by-query 清理旧切片，保证幂等
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagIndexService {

    private static final String INDEX_VERSION = "pdf-v1";

    private final VectorStore vectorStore;
    private final ElasticsearchClient es;

    @Value("${spring.ai.vectorstore.elasticsearch.index-name:rag-lvjing-index}")
    private String indexName;

    /**
     * 为 documentId 的所有切片构建向量索引。
     * 先删除旧数据，再批量写入新数据。
     */
    public void indexDocuments(String documentId, List<Document> docs) {
        if (docs == null || docs.isEmpty()) {
            return;
        }
        // 幂等：先删除该文档的旧向量
        deleteByDocumentId(documentId);

        try {
            vectorStore.add(docs);
            log.info("VectorStore indexed: documentId={} count={}", documentId, docs.size());
        } catch (Exception e) {
            log.error("VectorStore add failed: documentId={}", documentId, e);
            throw new BusinessException(ErrorCode.RAG_INDEX_FAILED, "知识索引写入失败");
        }
    }

    /**
     * 删除指定文档的全部向量。
     */
    public void deleteByDocumentId(String documentId) {
        try {
            if (!StringUtils.hasText(indexName)) {
                log.warn("ES index name not configured, skip vector deletion");
                return;
            }
            es.deleteByQuery(d -> d
                    .index(indexName)
                    .conflicts(Conflicts.Proceed)
                    .refresh(true)
                    .query(q -> q.term(t -> t
                            .field("metadata.documentId")
                            .value(v -> v.stringValue(documentId)))));
            log.info("VectorStore deleted for documentId={}", documentId);
        } catch (Exception e) {
            log.error("Vector delete failed: documentId={}", documentId, e);
            throw new BusinessException(ErrorCode.VECTOR_DELETE_FAILED, "旧知识切片删除失败");
        }
    }

    /**
     * 构造写入 VectorStore 的 Spring AI Document（包含完整 metadata）。
     */
    public Document buildVectorDocument(String documentId, String documentName,
                                         String chunkId, int page, int chunkIndex,
                                         String content, Integer startOffset, Integer endOffset) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("documentId", documentId);
        metadata.put("documentName", documentName);
        metadata.put("page", page);
        metadata.put("chunkId", chunkId);
        metadata.put("chunkIndex", chunkIndex);
        metadata.put("startOffset", startOffset != null ? startOffset : 0);
        metadata.put("endOffset", endOffset != null ? endOffset : 0);
        metadata.put("indexVersion", INDEX_VERSION);
        return new Document(content, metadata);
    }
}
