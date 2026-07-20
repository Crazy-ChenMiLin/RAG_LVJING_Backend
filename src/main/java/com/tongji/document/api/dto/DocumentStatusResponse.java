package com.tongji.document.api.dto;

import com.tongji.document.model.DocumentEntity;

public record DocumentStatusResponse(
        String status,
        Integer pageCount,
        String previewUrl,
        String downloadUrl,
        String errorMessage
) {
    public static DocumentStatusResponse from(DocumentEntity entity) {
        return new DocumentStatusResponse(
                entity.getStatus().name(),
                entity.getPageCount(),
                entity.getId() != null ? "/api/documents/" + entity.getId() + "/file" : null,
                entity.getId() != null ? "/api/documents/" + entity.getId() + "/file" : null,
                entity.getErrorMessage()
        );
    }
}
