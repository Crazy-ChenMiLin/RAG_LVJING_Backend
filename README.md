# AI 文献阅读器 - 后端 Spring Boot RAG 服务

> 技术栈：Java 21 · Spring Boot 3.2.4 · Spring AI 1.0.3 · MyBatis · Elasticsearch VectorStore · Apache PDFBox

## 快速启动

### 1. 环境准备

```bash
# Java 21+
java --version

# Maven 3.9+
mvn --version

# Docker（用于 Elasticsearch）
docker compose up -d
```

### 2. 环境变量

参考 `.env.example`，至少设置：

```bash
export OPENAI_API_KEY=sk-your-key
export OPENAI_BASE_URL=https://api.openai.com  # 或 MiMo 等 OpenAI 兼容 API
export OPENAI_CHAT_MODEL=gpt-4o-mini
export OPENAI_EMBEDDING_MODEL=text-embedding-3-small
export ES_URIS=http://localhost:9200
```

### 3. 构建和启动

```bash
# 编译 + 测试
mvn clean test

# 打包
mvn clean package -DskipTests

# 启动
java -jar target/rag-lvjing-backend-1.0-SNAPSHOT.jar
```

启动后访问：
- API: `http://localhost:8080`
- H2 Console: `http://localhost:8080/h2-console`（JDBC URL: `jdbc:h2:mem:rag_lvjing`）

### 4. 冒烟测试

```powershell
.\scripts\smoke-test.ps1
```

## 接口一览

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/documents` | 文档列表 |
| POST | `/api/documents` | 上传 PDF（multipart/form-data, 字段 `file`） |
| GET | `/api/documents/{id}` | 文档详情 |
| GET | `/api/documents/{id}/file` | 获取 PDF 文件流 |
| DELETE | `/api/documents/{id}` | 删除文档（含文件/Chunk/向量） |
| GET | `/api/documents/{id}/status` | 查询解析状态 |
| POST | `/api/documents/{id}/retry` | 重试解析 |
| POST | `/api/chat` | 普通问答 |
| POST | `/api/chat/stream` | 流式问答 SSE |

统一响应格式：`{ "code": 0, "message": "success", "data": {...} }`

## RAG 链路

```
PDF 上传
→ 本地存储 → 状态 PARSING
→ 异步 PDFBox 按页解析
→ 页内 Chunk（800 字符 / 100 重叠）
→ Embedding → Elasticsearch VectorStore
→ 状态 READY

问答时：
原问题向量召回 + HyDE 向量召回 + 可选 BM25
→ RRF(K=60) 融合
→ 可选 Rerank
→ LLM 回答 + 页码引用
→ SSE 流式输出（content/citation/done/error）
```

## 配置要点

```yaml
rag:
  chunk:
    max-size: 800
    overlap: 100
  retrieval:
    top-k: 5
    similarity-threshold: 0.30
    bm25-enabled: false
    rerank-enabled: false
    graph-enabled: false
```

## 开发数据库

默认使用 H2 内存数据库（`jdbc:h2:mem:rag_lvjing`），无需外部 MySQL。表结构见 `src/main/resources/db/schema.sql`。

生产环境通过 `SPRING_PROFILES_ACTIVE=prod` 切换 MySQL。

## 文件存储

首版本地文件系统（`./data/documents/`），通过 `FileStorageService` 接口抽象，后续可替换 MinIO。

## 后续扩展点

- 多文档联合问答
- 知识图谱
- Rerank 集成
- 对话历史持久化
- MinIO 存储
- 深色模式
- PDF 坐标级高亮
- 移动端适配
