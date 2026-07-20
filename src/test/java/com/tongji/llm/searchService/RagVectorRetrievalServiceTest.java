package com.tongji.llm.searchService;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RagVectorRetrievalServiceTest {

    private final VectorStore mockVectorStore = mock(VectorStore.class);
    private final RagVectorRetrievalService service = new RagVectorRetrievalService(mockVectorStore);

    @Test
    void emptyQueryReturnsEmpty() {
        assertThat(service.search("doc-1", "", 5)).isEmpty();
        assertThat(service.search("doc-1", null, 5)).isEmpty();
    }

    @Test
    void zeroTopKReturnsEmpty() {
        assertThat(service.search("doc-1", "query", 0)).isEmpty();
    }

    @Test
    void filtersEmptyTextDocs() {
        when(mockVectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(
                        new Document(" ", Map.of("chunkId", "1")),  // blank text
                        new Document("valid text", Map.of("chunkId", "2"))
                ));
        List<Document> result = service.search("doc-1", "query", 5);
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().getText()).isEqualTo("valid text");
    }
}
