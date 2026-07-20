package com.tongji.llm.searchService;

import com.tongji.llm.DTO.RagRetrievalResultDTO;
import com.tongji.llm.enhanceService.HyDEService;
import com.tongji.llm.enhanceService.RrfFusionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * RAG 检索总编排：原问题向量召回、HyDE 向量召回、可选 BM25 召回，再用 RRF 融合。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagRetrievalService {
    private final RagVectorRetrievalService vectorRetrievalService;
    private final RagBm25RetrievalService bm25RetrievalService;
    private final HyDEService hydeService;
    private final RrfFusionService rrfFusion;

    @Value("${rag.retrieval.bm25-enabled:false}")
    private boolean bm25Enabled;

    public RagRetrievalResultDTO retrieveForDocument(String documentId, String question, int topK) {
        // HyDE 生成假设性答案
        String hypotheticalAnswer = hydeService.generateHypotheticalAnswer(question);

        // 原问题向量召回
        List<Document> originalDocs = vectorRetrievalService.search(documentId, question, topK);

        // HyDE 向量召回
        List<Document> hydeDocs = StringUtils.hasText(hypotheticalAnswer)
                ? vectorRetrievalService.search(documentId, hypotheticalAnswer, topK)
                : List.of();

        // 可选 BM25 关键词召回
        List<Document> keywordDocs = bm25Enabled
                ? bm25RetrievalService.search(documentId, question, topK)
                : List.of();

        // RRF 融合
        List<List<Document>> rankedLists = nonEmptyLists(originalDocs, hydeDocs, keywordDocs);
        List<Document> fusedDocs = rankedLists.size() <= 1
                ? rankedLists.stream().findFirst().orElse(List.of()).stream().limit(topK).toList()
                : rrfFusion.fuse(rankedLists, topK);

        log.info("RAG retrieval documentId={} original={} hyde={} keyword={} fused={}",
                documentId, chunkIds(originalDocs), chunkIds(hydeDocs), chunkIds(keywordDocs), chunkIds(fusedDocs));
        return new RagRetrievalResultDTO(
                hypotheticalAnswer,
                RagVectorRetrievalService.MIN_SIMILARITY_SCORE,
                originalDocs,
                hydeDocs,
                keywordDocs,
                fusedDocs
        );
    }

    @SafeVarargs
    private final List<List<Document>> nonEmptyLists(List<Document>... lists) {
        List<List<Document>> result = new ArrayList<>();
        for (List<Document> list : lists) {
            if (list != null && !list.isEmpty()) {
                result.add(list);
            }
        }
        return result;
    }

    private List<String> chunkIds(List<Document> docs) {
        return docs.stream()
                .map(document -> String.valueOf(document.getMetadata().get("chunkId")))
                .toList();
    }
}
