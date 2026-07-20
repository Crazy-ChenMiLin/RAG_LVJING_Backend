package com.tongji.document.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 异步任务代理：解耦 @Async 与 DocumentParseService，避免循环依赖。
 */
@Component
@RequiredArgsConstructor
public class AsyncDocumentParseRunner {

    private final DocumentParseService parseService;

    @Async
    public void run(String documentId) {
        parseService.doParse(documentId);
    }
}
