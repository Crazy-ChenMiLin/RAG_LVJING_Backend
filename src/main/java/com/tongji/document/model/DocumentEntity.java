package com.tongji.document.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文档实体，与 Spring AI 的 org.springframework.ai.document.Document 严格区分。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentEntity {
    private String id;
    private String name;
    private String originalName;
    private long size;
    private DocumentStatus status;
    private Integer pageCount;
    private String storagePath;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime lastOpenedAt;
}
