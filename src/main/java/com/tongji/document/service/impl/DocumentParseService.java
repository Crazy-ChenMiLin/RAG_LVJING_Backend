package com.tongji.document.service.impl;

import com.tongji.common.config.RagProperties;
import com.tongji.document.mapper.DocumentChunkMapper;
import com.tongji.document.mapper.DocumentMapper;
import com.tongji.document.model.DocumentChunk;
import com.tongji.document.model.DocumentEntity;
import com.tongji.document.model.DocumentStatus;
import com.tongji.document.service.PdfTextExtractService;
import com.tongji.llm.searchService.RagIndexService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 异步 PDF 解析编排：逐页提取文本 → 页内切片 → 写入 Chunk 表 → 写入 VectorStore。
 * 注意：通过注入自身代理解决 Spring @Async 自调用问题。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentParseService {

    private final DocumentMapper documentMapper;
    private final DocumentChunkMapper chunkMapper;
    private final PdfTextExtractService pdfExtract;
    private final RagIndexService ragIndexService;
    private final RagProperties ragProperties;
    private final DocumentParseService self;

    @Async
    public void parseAsync(String documentId) {
        self.doParse(documentId);
    }

    public void doParse(String documentId) {
        log.info("Starting async parse: documentId={}", documentId);
        DocumentEntity entity = documentMapper.findById(documentId);
        if (entity == null || entity.getStoragePath() == null) {
            log.error("Document or storage path not found: documentId={}", documentId);
            return;
        }

        try {
            // 1. 按页提取文本
            List<String> pageTexts = pdfExtract.extractByPage(entity.getStoragePath());
            int totalPages = pageTexts.size();
            log.info("PDF extracted: documentId={} pages={}", documentId, totalPages);

            // 2. 对每页文本进行 Chunk
            List<DocumentChunk> allChunks = new ArrayList<>();
            List<org.springframework.ai.document.Document> vectorDocs = new ArrayList<>();

            int maxSize = ragProperties.getChunk().getMaxSize();
            int overlap = ragProperties.getChunk().getOverlap();

            for (int pageIdx = 0; pageIdx < pageTexts.size(); pageIdx++) {
                int pageNumber = pageIdx + 1;
                String pageText = pageTexts.get(pageIdx);
                if (!StringUtils.hasText(pageText)) {
                    continue;
                }

                List<DocumentChunk> pageChunks = chunkPageText(
                        documentId, entity.getName(), pageNumber, pageText, maxSize, overlap);
                allChunks.addAll(pageChunks);

                for (DocumentChunk chunk : pageChunks) {
                    org.springframework.ai.document.Document vectorDoc = ragIndexService.buildVectorDocument(
                            documentId,
                            entity.getName(),
                            chunk.getId(),
                            pageNumber,
                            chunk.getChunkIndex(),
                            chunk.getContent(),
                            chunk.getStartOffset(),
                            chunk.getEndOffset());
                    vectorDocs.add(vectorDoc);
                }
            }

            // 3. 批量写入 Chunk 表
            if (!allChunks.isEmpty()) {
                chunkMapper.batchInsert(allChunks);
                log.info("Chunks saved: documentId={} count={}", documentId, allChunks.size());
            }

            // 4. 写入 VectorStore
            if (!vectorDocs.isEmpty()) {
                ragIndexService.indexDocuments(documentId, vectorDocs);
                log.info("Vector index done: documentId={} count={}", documentId, vectorDocs.size());
            }

            // 5. 更新状态为 READY
            documentMapper.updatePageCountAndStatus(documentId, totalPages, DocumentStatus.READY.name());
            log.info("Parse completed: documentId={} pages={} chunks={}", documentId, totalPages, allChunks.size());

        } catch (Exception e) {
            log.error("Parse failed: documentId={}", documentId, e);
            documentMapper.updateStatus(documentId, DocumentStatus.FAILED.name(),
                    e.getMessage() != null ? e.getMessage().substring(0, Math.min(e.getMessage().length(), 2000)) : "解析失败");
        }
    }

    /**
     * 对单页文本进行固定长度 + 重叠切片。
     */
    private List<DocumentChunk> chunkPageText(String documentId, String documentName,
                                              int page, String text, int maxSize, int overlap) {
        List<DocumentChunk> chunks = new ArrayList<>();
        text = text.replaceAll("\\s+", " ").trim();
        if (text.isEmpty()) {
            return chunks;
        }

        int start = 0;
        int chunkIdx = 0;
        while (start < text.length()) {
            int end = Math.min(start + maxSize, text.length());
            String chunkText = text.substring(start, end);
            String chunkId = documentId + "#" + page + "#" + chunkIdx;

            DocumentChunk chunk = DocumentChunk.builder()
                    .id(chunkId)
                    .documentId(documentId)
                    .page(page)
                    .chunkIndex(chunkIdx)
                    .content(chunkText)
                    .startOffset(start)
                    .endOffset(end)
                    .createdAt(LocalDateTime.now())
                    .build();
            chunks.add(chunk);

            if (end >= text.length()) break;
            start = Math.max(end - overlap, start + 1);
            chunkIdx++;
        }
        return chunks;
    }
}
