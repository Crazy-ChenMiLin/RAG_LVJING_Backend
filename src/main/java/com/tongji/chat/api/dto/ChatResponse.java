package com.tongji.chat.api.dto;

import java.util.List;

public record ChatResponse(
        String conversationId,
        String answer,
        List<Citation> citations
) {}
