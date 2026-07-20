package com.tongji.llm.enhanceService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 查询改写服务：结合对话历史将用户问题改写为独立的检索问题。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QueryRewriteService {
    private final ChatClient chatClient;

    /**
     * 如果无历史消息，直接返回原问题。
     */
    public String rewrite(String originalQuestion, String historySummary) {
        if (!StringUtils.hasText(originalQuestion)
                || !StringUtils.hasText(historySummary)) {
            return originalQuestion;
        }

        String system = "你是 RAG 查询改写器。把用户当前问题改写成一个独立、完整的中文检索问题。只输出检索问题。";
        String user = "对话历史：\n" + historySummary
                + "\n\n当前问题：\n" + originalQuestion.trim()
                + "\n\n独立检索问题：";

        try {
            String rewritten = chatClient
                    .prompt()
                    .system(system)
                    .user(user)
                    .options(OpenAiChatOptions.builder().temperature(0.0).build())
                    .call()
                    .content();
            return StringUtils.hasText(rewritten) ? rewritten.trim() : originalQuestion;
        } catch (Exception e) {
            log.warn("Query rewrite failed, fallback to original question: {}", e.getMessage());
            return originalQuestion;
        }
    }
}
