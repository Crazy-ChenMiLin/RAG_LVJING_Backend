package com.tongji.llm.DTO;

import org.springframework.ai.document.Document;

import java.util.List;

/**
 * Rerank 后的检索结果。
 */
public record RagRetrievalResultRankDTO(
        RagRetrievalResultDTO retrieval,
        List<Document> rerankedDocs,
        List<Document> answerDocs
) {
    public RagRetrievalResultRankDTO {
        rerankedDocs = List.copyOf(rerankedDocs);
        answerDocs = List.copyOf(answerDocs);
    }
}
