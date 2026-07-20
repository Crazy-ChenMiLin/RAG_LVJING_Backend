package com.tongji.chat.service;

import com.tongji.chat.api.dto.Citation;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CitationAssemblerTest {

    private final CitationAssembler assembler = new CitationAssembler();

    @Test
    void assembleFromAnswerDocs() {
        Document doc1 = new Document("这是第一个引用文本",
                Map.of("chunkId", "doc-1#3#0", "documentId", "doc-1",
                        "documentName", "paper.pdf", "page", 3));
        Document doc2 = new Document("这是第二个引用文本",
                Map.of("chunkId", "doc-1#5#1", "documentId", "doc-1",
                        "documentName", "paper.pdf", "page", 5));

        List<Citation> citations = assembler.assemble(List.of(doc1, doc2));
        assertThat(citations).hasSize(2);
        assertThat(citations.get(0).page()).isEqualTo(3);
        assertThat(citations.get(1).page()).isEqualTo(5);
    }

    @Test
    void dedupDuplicates() {
        Document doc = new Document("重复的文本",
                Map.of("chunkId", "doc-1#3#0", "documentId", "doc-1", "page", 3));
        List<Citation> citations = assembler.assemble(List.of(doc, doc));
        assertThat(citations).hasSize(1);
    }

    @Test
    void skipMissingPage() {
        Document doc = new Document("无页码",
                Map.of("chunkId", "doc-1#0#0", "documentId", "doc-1"));
        List<Citation> citations = assembler.assemble(List.of(doc));
        assertThat(citations).isEmpty();
    }

    @Test
    void skipInvalidPage() {
        Document doc = new Document("无效页码",
                Map.of("chunkId", "doc-1#0#0", "documentId", "doc-1", "page", -1));
        List<Citation> citations = assembler.assemble(List.of(doc));
        assertThat(citations).isEmpty();
    }

    @Test
    void truncateLongContent() {
        String longText = "A".repeat(600);
        Document doc = new Document(longText,
                Map.of("chunkId", "doc-1#1#0", "documentId", "doc-1", "page", 1));
        List<Citation> citations = assembler.assemble(List.of(doc));
        assertThat(citations).hasSize(1);
        assertThat(citations.get(0).content()).endsWith("...");
        assertThat(citations.get(0).content().length()).isLessThanOrEqualTo(503);
    }

    @Test
    void emptyDocsReturnEmpty() {
        assertThat(assembler.assemble(List.of())).isEmpty();
    }
}
