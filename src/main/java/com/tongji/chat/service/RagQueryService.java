package com.tongji.chat.service;

import com.tongji.chat.api.dto.ChatResponse;
import com.tongji.chat.api.dto.ChatStreamEvent;
import com.tongji.chat.api.dto.Citation;
import com.tongji.common.exception.BusinessException;
import com.tongji.common.exception.ErrorCode;
import com.tongji.document.mapper.DocumentMapper;
import com.tongji.document.model.DocumentEntity;
import com.tongji.document.model.DocumentStatus;
import com.tongji.llm.DTO.RagRetrievalResultDTO;
import com.tongji.llm.DTO.RagRetrievalResultRankDTO;
import com.tongji.llm.enhanceService.QueryRewriteService;
import com.tongji.llm.enhanceService.RerankService;
import com.tongji.llm.searchService.RagRetrievalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 问答服务：校验文档状态、检索、Rerank、LLM 回答、引用组装。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagQueryService {
    private final ChatClient chatClient;
    private final RagRetrievalService retrievalService;
    private final QueryRewriteService queryRewriteService;
    private final RerankService rerankService;
    private final CitationAssembler citationAssembler;
    private final DocumentMapper documentMapper;

    @Value("${rag.retrieval.top-k:5}")
    private int topK;

    // ==================== 普通问答 ====================

    public ChatResponse chat(String documentId, String question) {
        DocumentEntity doc = requireReadyDocument(documentId);
        long startTime = System.currentTimeMillis();

        // 检索
        RagRetrievalResultDTO retrieval = retrievalService.retrieveForDocument(documentId, question, topK);

        // Rerank（可配置关闭）
        List<Document> answerDocs = rerankDocs(question, retrieval, topK);

        // 构造 Prompt 并调用 LLM
        String answer = callLlm(question, answerDocs, doc.getName());

        // 生成引用
        List<Citation> citations = citationAssembler.assemble(answerDocs);

        long elapsed = System.currentTimeMillis() - startTime;
        log.info("Chat completed: documentId={} questionLen={} original={} hyde={} keyword={} fused={} answerDocs={} elapsed={}ms",
                documentId, question.length(),
                retrieval.originalDocs().size(), retrieval.hydeDocs().size(),
                retrieval.keywordDocs().size(), retrieval.fusedDocs().size(),
                answerDocs.size(), elapsed);

        String conversationId = UUID.randomUUID().toString();
        return new ChatResponse(conversationId, answer, citations);
    }

    // ==================== 流式问答 SSE ====================

    public Flux<ServerSentEvent<ChatStreamEvent>> chatStream(String documentId, String question) {
        DocumentEntity doc = requireReadyDocument(documentId);
        long startTime = System.currentTimeMillis();

        // 检索
        RagRetrievalResultDTO retrieval = retrievalService.retrieveForDocument(documentId, question, topK);
        List<Document> answerDocs = rerankDocs(question, retrieval, topK);
        List<Citation> citations = citationAssembler.assemble(answerDocs);

        String conversationId = UUID.randomUUID().toString();

        // 构造 Context（含页码标注）
        String context = buildContextWithPageRefs(answerDocs);

        if (!StringUtils.hasText(context)) {
            // 无检索结果：直接返回错误消息并完成
            return Flux.just(
                    event("content", "未找到与问题相关的文档内容，请换一种问法后再试。"),
                    event("done", conversationId, null)
            );
        }

        // 流式调用 LLM
        String system = systemPrompt();
        String user = "问题：" + question + "\n\n上下文（仅来自当前文档 " + doc.getName() + "）：\n" + context
                + "\n\n请基于以上上下文作答。";

        Flux<ChatStreamEvent> contentStream = chatClient
                .prompt()
                .system(system)
                .user(user)
                .options(OpenAiChatOptions.builder().temperature(0.2).build())
                .stream()
                .content()
                .map(chunk -> ChatStreamEvent.builder().type("content").content(chunk).build())
                .doOnError(e -> log.error("LLM stream error: documentId={}", documentId, e))
                .onErrorResume(e -> Flux.just(
                        ChatStreamEvent.builder().type("error").message("模型服务暂时不可用").build()
                ));

        // 引用事件
        Flux<ChatStreamEvent> citationEvents = Flux.fromIterable(citations)
                .map(c -> ChatStreamEvent.builder().type("citation").citation(c).build());

        // 完成事件
        Flux<ChatStreamEvent> doneEvent = Flux.just(
                ChatStreamEvent.builder().type("done").conversationId(conversationId).build()
        );

        Flux<ChatStreamEvent> allEvents = Flux.concat(contentStream, citationEvents, doneEvent);
        return allEvents.map(e -> ServerSentEvent.<ChatStreamEvent>builder()
                .event("message")
                .data(e)
                .build());
    }

    // ==================== 内部方法 ====================

    private DocumentEntity requireReadyDocument(String documentId) {
        DocumentEntity doc = documentMapper.findById(documentId);
        if (doc == null) {
            throw new BusinessException(ErrorCode.DOCUMENT_NOT_FOUND);
        }
        if (doc.getStatus() != DocumentStatus.READY) {
            throw new BusinessException(ErrorCode.DOCUMENT_NOT_READY,
                    "文档状态为 " + doc.getStatus() + "，请在解析完成后提问");
        }
        return doc;
    }

    private List<Document> rerankDocs(String question, RagRetrievalResultDTO retrieval, int topK) {
        List<Document> rerankedDocs = rerankService.rerank(question, retrieval.fusedDocs(), topK);
        if (rerankedDocs == null || rerankedDocs.isEmpty()) {
            rerankedDocs = retrieval.fusedDocs().stream().limit(topK).toList();
        }
        return rerankedDocs;
    }

    private String callLlm(String question, List<Document> answerDocs, String documentName) {
        String context = buildContextWithPageRefs(answerDocs);
        if (!StringUtils.hasText(context)) {
            return "未找到与问题相关的文档内容，请换一种问法后再试。";
        }

        String system = systemPrompt();
        String user = "问题：" + question + "\n\n上下文（仅来自当前文档 " + documentName + "）：\n" + context
                + "\n\n请基于以上上下文作答。";

        try {
            return chatClient
                    .prompt()
                    .system(system)
                    .user(user)
                    .options(OpenAiChatOptions.builder().temperature(0.2).build())
                    .call()
                    .content();
        } catch (Exception e) {
            log.error("LLM call failed", e);
            throw new BusinessException(ErrorCode.MODEL_CALL_FAILED, "模型调用失败");
        }
    }

    private String systemPrompt() {
        return "你是AI文献阅读助手。只能依据提供的论文上下文回答。"
                + "无法从上下文确定时，要明确说明无法确定。"
                + "不能编造页码、实验数据或论文结论。"
                + "答案使用用户提问的语言。";
    }

    private String buildContextWithPageRefs(List<Document> docs) {
        if (docs == null || docs.isEmpty()) {
            return "";
        }
        return docs.stream()
                .map(d -> {
                    int page = extractPage(d);
                    return "[来源：第 " + page + " 页]\n" + d.getText();
                })
                .collect(Collectors.joining("\n\n---\n\n"));
    }

    private int extractPage(Document doc) {
        Object pageVal = doc.getMetadata().get("page");
        if (pageVal instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(pageVal));
        } catch (Exception e) {
            return 0;
        }
    }

    private ServerSentEvent<ChatStreamEvent> event(String type, String content) {
        return ServerSentEvent.<ChatStreamEvent>builder()
                .event("message")
                .data(ChatStreamEvent.builder().type(type).content(content).build())
                .build();
    }

    private ServerSentEvent<ChatStreamEvent> event(String type, String conversationId, Void unused) {
        return ServerSentEvent.<ChatStreamEvent>builder()
                .event("message")
                .data(ChatStreamEvent.builder().type(type).conversationId(conversationId).build())
                .build();
    }
}
