package com.tongji.llm.enhanceService;

import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RRF（Reciprocal Rank Fusion，倒数排名融合）
 * 多路召回结果融合排序。
 */
@Component
public class RrfFusionService {

    /** RRF 平滑参数，业界默认使用 60 */
    private static final int RRF_K = 60;

    /**
     * 多路召回结果融合。
     *
     * @param rankedLists 多个召回结果列表，例如 [原问题向量结果, HyDE向量结果, BM25结果]
     * @param topK 最终保留的文档数
     * @return RRF 排序后的文档列表
     */
    public List<Document> fuse(List<List<Document>> rankedLists, int topK) {
        Map<String, Double> scores = new HashMap<>();
        Map<String, Document> documents = new LinkedHashMap<>();

        for (List<Document> rankedList : rankedLists) {
            for (int index = 0; index < rankedList.size(); index++) {
                Document document = rankedList.get(index);
                String key = documentKey(document);
                documents.putIfAbsent(key, document);
                double score = 1.0 / (RRF_K + index + 1);
                scores.merge(key, score, Double::sum);
            }
        }

        List<String> keys = new ArrayList<>(documents.keySet());
        keys.sort(Comparator
                .comparingDouble((String key) -> scores.getOrDefault(key, 0.0))
                .reversed()
                .thenComparing(key -> key));

        return keys.stream()
                .limit(Math.max(1, topK))
                .map(documents::get)
                .toList();
    }

    /**
     * 获取文档唯一标识：优先使用 chunkId，
     * 备用键使用 documentId + page + chunkIndex + content。
     */
    private String documentKey(Document document) {
        Object chunkId = document.getMetadata().get("chunkId");
        if (chunkId != null) {
            return String.valueOf(chunkId);
        }
        // 备用键：不再使用 postId
        Object documentId = document.getMetadata().get("documentId");
        Object page = document.getMetadata().get("page");
        Object chunkIndex = document.getMetadata().get("chunkIndex");
        return String.valueOf(documentId) + "|"
                + String.valueOf(page) + "|"
                + String.valueOf(chunkIndex) + "|"
                + (document.getText() != null ? document.getText().hashCode() : "");
    }
}
