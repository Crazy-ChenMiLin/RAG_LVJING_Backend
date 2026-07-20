package com.tongji.chat.api.dto;

/**
 * 问答引用来源，与前端 Citation 接口契约一致。
 */
public record Citation(
        String id,
        String documentId,
        String documentName,
        int page,
        String content,
        Double score
) {}
