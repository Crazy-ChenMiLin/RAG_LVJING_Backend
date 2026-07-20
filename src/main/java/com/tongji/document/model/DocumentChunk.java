package com.tongji.document.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentChunk {
    /** {documentId}#{page}#{chunkIndex} */
    private String id;
    private String documentId;
    private int page;
    private int chunkIndex;
    private String content;
    private Integer startOffset;
    private Integer endOffset;
    private LocalDateTime createdAt;
}
