package com.tongji.chat.service;

import com.tongji.chat.api.dto.Citation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 从检索结果文档中提取引用来源，去重并映射为前端可用的 Citation 结构。
 */
@Slf4j
@Component
public class CitationAssembler {

    private static final int MAX_CONTENT_LENGTH = 500;

    /**
     * 从 answerDocs 生成引用列表：去重，按顺序返回，截断过长文本。
     */
    public List<Citation> assemble(List<Document> answerDocs) {
        if (answerDocs == null || answerDocs.isEmpty()) {
            return List.of();
        }

        Map<String, Citation> seen = new LinkedHashMap<>();
        for (Document doc : answerDocs) {
            // 必须有页码才作为有效引用
            Integer page = extractPage(doc);
            if (page == null || page < 1) {
                log.warn("Skipping citation with missing/invalid page: chunkId={}",
                        doc.getMetadata().get("chunkId"));
                continue;
            }

            String chunkId = stringVal(doc.getMetadata().get("chunkId"));
            if (chunkId.isEmpty()) {
                continue;
            }
            if (seen.containsKey(chunkId)) {
                continue; // 去重
            }

            String content = doc.getText() != null ? doc.getText() : "";
            if (content.length() > MAX_CONTENT_LENGTH) {
                content = content.substring(0, MAX_CONTENT_LENGTH) + "...";
            }

            Citation citation = new Citation(
                    chunkId,
                    stringVal(doc.getMetadata().get("documentId")),
                    stringVal(doc.getMetadata().get("documentName")),
                    page,
                    content,
                    doc.getScore()
            );
            seen.put(chunkId, citation);
        }
        return List.copyOf(seen.values());
    }

    private Integer extractPage(Document doc) {
        Object pageVal = doc.getMetadata().get("page");
        if (pageVal == null) return null;
        if (pageVal instanceof Number n) {
            int page = n.intValue();
            return page >= 1 ? page : null;
        }
        try {
            int page = Integer.parseInt(String.valueOf(pageVal));
            return page >= 1 ? page : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String stringVal(Object val) {
        return val == null ? "" : String.valueOf(val);
    }
}
