package com.tongji.chat.api;

import com.tongji.chat.api.dto.ChatRequest;
import com.tongji.chat.api.dto.ChatResponse;
import com.tongji.chat.api.dto.ChatStreamEvent;
import com.tongji.chat.service.RagQueryService;
import com.tongji.common.api.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

@Slf4j
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final RagQueryService ragQueryService;

    /** POST /api/chat — 普通问答 */
    @PostMapping
    public ApiResponse<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        ChatResponse response = ragQueryService.chat(request.getDocumentId(), request.getQuestion());
        return ApiResponse.success(response);
    }

    /** POST /api/chat/stream — 流式问答 SSE */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<ChatStreamEvent>> chatStream(
            @Valid @RequestBody ChatRequest request) {
        log.info("SSE stream start: documentId={} questionLen={}", request.getDocumentId(), request.getQuestion().length());
        return ragQueryService.chatStream(request.getDocumentId(), request.getQuestion());
    }
}
