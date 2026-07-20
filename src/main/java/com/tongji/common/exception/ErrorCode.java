package com.tongji.common.exception;

import lombok.Getter;

@Getter
public enum ErrorCode {
    DOCUMENT_NOT_FOUND(40401, "文档不存在"),
    DOCUMENT_NOT_READY(40402, "文档尚未解析完成"),
    INVALID_FILE(40001, "文件格式不支持，仅允许 PDF"),
    FILE_TOO_LARGE(40002, "文件大小超过限制（最大 50MB）"),
    PDF_PARSE_FAILED(50001, "PDF 解析失败"),
    RAG_INDEX_FAILED(50002, "知识索引写入失败"),
    RAG_RETRIEVAL_FAILED(50003, "知识检索失败"),
    MODEL_CALL_FAILED(50004, "模型调用失败"),
    VECTOR_DELETE_FAILED(50005, "向量删除失败"),
    BAD_REQUEST(40003, "请求参数错误"),
    INTERNAL_ERROR(50099, "服务器内部错误");

    private final int code;
    private final String defaultMessage;

    ErrorCode(int code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }
}
