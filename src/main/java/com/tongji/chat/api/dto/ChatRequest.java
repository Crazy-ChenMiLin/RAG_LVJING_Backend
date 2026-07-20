package com.tongji.chat.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 问答请求体，与前端 ChatRequest 契约一致。
 */
@Data
public class ChatRequest {
    @NotBlank(message = "documentId 不能为空")
    private String documentId;

    /** conversationId 可空，首版保留字段供后续扩展 */
    private String conversationId;

    @NotBlank(message = "问题不能为空")
    @Size(max = 2000, message = "问题最长 2000 字符")
    private String question;
}
