package com.tongji.document.api.dto;

import com.tongji.document.model.DocumentEntity;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record DocumentResponse(
        String id,
        String name,
        String originalName,
        long size,
        String status,
        Integer pageCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime lastOpenedAt,
        String previewUrl,
        String downloadUrl,
        String errorMessage
) {
    public static DocumentResponse from(DocumentEntity entity) {
        return DocumentResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .originalName(entity.getOriginalName())
                .size(entity.getSize())
                .status(entity.getStatus().name())
                .pageCount(entity.getPageCount())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .lastOpenedAt(entity.getLastOpenedAt())
                .previewUrl("/api/documents/" + entity.getId() + "/file")
                .downloadUrl("/api/documents/" + entity.getId() + "/file")
                .errorMessage(entity.getErrorMessage())
                .build();
    }
}
