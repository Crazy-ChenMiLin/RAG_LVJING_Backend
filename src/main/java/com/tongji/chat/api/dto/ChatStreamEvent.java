package com.tongji.chat.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

/**
 * SSE 流式事件，与前端 StreamEvent 类型契约一致。
 * 四种类型：content / citation / done / error
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChatStreamEvent {
    private String type;
    private String content;
    private Citation citation;
    private String conversationId;
    private String message;
}
