package com.tongji.llm.searchService;

import com.tongji.llm.enhanceService.RrfFusionService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RrfFusionTest {

    private final RrfFusionService fusion = new RrfFusionService();

    @Test
    void documentFoundByBothRoutesRanksAheadOfSingleRouteDocuments() {
        Document originalOnly = document("doc-1#1#0", "原问题命中的切片");
        Document shared = document("doc-1#1#1", "两路共同命中的切片");
        Document hydeOnly = document("doc-1#1#2", "HyDE 命中的切片");

        List<Document> result = fusion.fuse(
                List.of(
                        List.of(originalOnly, shared),
                        List.of(shared, hydeOnly)
                ),
                3
        );

        assertThat(result)
                .extracting(document -> document.getMetadata().get("chunkId"))
                .containsExactly("doc-1#1#1", "doc-1#1#0", "doc-1#1#2");
    }

    @Test
    void duplicateChunkIsReturnedOnlyOnce() {
        Document firstCopy = document("doc-1#1#0", "第一次召回");
        Document secondCopy = document("doc-1#1#0", "第二次召回");

        List<Document> result = fusion.fuse(
                List.of(List.of(firstCopy), List.of(secondCopy)),
                5
        );

        assertThat(result).hasSize(1);
    }

    @Test
    void fusionSortStability() {
        Document a = document("A", "doc A");
        Document b = document("B", "doc B");

        List<Document> result1 = fusion.fuse(List.of(List.of(a, b)), 2);
        List<Document> result2 = fusion.fuse(List.of(List.of(a, b)), 2);
        assertThat(result1).isEqualTo(result2);
    }

    @Test
    void emptyListsReturnEmpty() {
        List<Document> result = fusion.fuse(List.of(), 5);
        assertThat(result).isEmpty();
    }

    @Test
    void fallbackKeyWorksWhenChunkIdMissing() {
        Document doc = new Document("some text", Map.of(
                "documentId", "doc-123",
                "page", 3,
                "chunkIndex", 0
        ));
        List<Document> result = fusion.fuse(List.of(List.of(doc)), 3);
        assertThat(result).hasSize(1);
    }

    private Document document(String chunkId, String text) {
        return new Document(text, Map.of("documentId", "doc-1", "chunkId", chunkId, "page", 1));
    }
}
