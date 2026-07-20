-- AI 文献阅读器数据库表结构
-- H2 兼容语法（MySQL MODE）

CREATE TABLE IF NOT EXISTS document (
    id          VARCHAR(36)   PRIMARY KEY COMMENT '文档UUID',
    name        VARCHAR(500)  NOT NULL COMMENT '显示名称',
    original_name VARCHAR(500) COMMENT '原始文件名',
    size        BIGINT        NOT NULL DEFAULT 0 COMMENT '文件大小(字节)',
    status      VARCHAR(20)   NOT NULL DEFAULT 'UPLOADING' COMMENT '状态：UPLOADING/PARSING/READY/FAILED',
    page_count  INT           COMMENT 'PDF总页数',
    storage_path VARCHAR(1000) COMMENT '本地文件存储路径',
    error_message VARCHAR(2000) COMMENT '失败时的错误信息',
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    last_opened_at TIMESTAMP  COMMENT '最后打开时间'
);

CREATE TABLE IF NOT EXISTS document_chunk (
    id           VARCHAR(100)  PRIMARY KEY COMMENT 'Chunk唯一标识：{documentId}#{page}#{chunkIndex}',
    document_id  VARCHAR(36)   NOT NULL COMMENT '所属文档ID',
    page         INT           NOT NULL COMMENT 'PDF页码(从1开始)',
    chunk_index  INT           NOT NULL COMMENT '页内Chunk序号(从0开始)',
    content      CLOB          NOT NULL COMMENT 'Chunk文本内容',
    start_offset INT           COMMENT '页内起始偏移',
    end_offset   INT           COMMENT '页内结束偏移',
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    CONSTRAINT fk_chunk_document FOREIGN KEY (document_id) REFERENCES document(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_chunk_document_id ON document_chunk(document_id);
CREATE INDEX IF NOT EXISTS idx_chunk_document_page ON document_chunk(document_id, page);
CREATE INDEX IF NOT EXISTS idx_document_status ON document(status);
