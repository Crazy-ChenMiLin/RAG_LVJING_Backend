package com.tongji.document.service;

import com.tongji.common.exception.BusinessException;
import com.tongji.common.exception.ErrorCode;
import com.tongji.document.api.dto.DocumentResponse;
import com.tongji.document.api.dto.DocumentStatusResponse;
import com.tongji.document.mapper.DocumentChunkMapper;
import com.tongji.document.mapper.DocumentMapper;
import com.tongji.document.model.DocumentEntity;
import com.tongji.document.model.DocumentStatus;
import com.tongji.document.service.impl.DocumentParseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentService {

    private final DocumentMapper documentMapper;
    private final DocumentChunkMapper chunkMapper;
    private final FileStorageService fileStorageService;
    private final DocumentParseService parseService;

    private static final long MAX_FILE_SIZE = 50 * 1024 * 1024L; // 50MB
    private static final byte[] PDF_HEADER = new byte[]{'%', 'P', 'D', 'F', '-'};

    // ==================== 查询 ====================

    public List<DocumentResponse> listDocuments() {
        return documentMapper.findAll().stream()
                .map(DocumentResponse::from)
                .toList();
    }

    public DocumentResponse getDocument(String id) {
        DocumentEntity entity = requireDocument(id);
        return DocumentResponse.from(entity);
    }

    public DocumentStatusResponse getStatus(String id) {
        DocumentEntity entity = requireDocument(id);
        return DocumentStatusResponse.from(entity);
    }

    // ==================== 上传 ====================

    @Transactional
    public DocumentResponse upload(MultipartFile file) {
        validateFile(file);

        String documentId = UUID.randomUUID().toString();
        String originalName = file.getOriginalFilename();
        String name = originalName != null ? originalName : "untitled.pdf";

        // 1. 保存文件
        String storagePath = fileStorageService.save(file, documentId);

        // 2. 创建文档记录
        DocumentEntity entity = DocumentEntity.builder()
                .id(documentId)
                .name(name)
                .originalName(originalName)
                .size(file.getSize())
                .status(DocumentStatus.PARSING)
                .storagePath(storagePath)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        documentMapper.insert(entity);

        // 3. 异步解析
        parseService.parseAsync(documentId);
        log.info("Document uploaded: id={} name={}", documentId, name);

        return DocumentResponse.from(entity);
    }

    // ==================== 文件读取 ====================

    public Resource getFile(String documentId) {
        DocumentEntity entity = requireDocument(documentId);
        if (entity.getStoragePath() == null) {
            throw new BusinessException(ErrorCode.DOCUMENT_NOT_FOUND, "文件路径不存在");
        }
        return fileStorageService.load(entity.getStoragePath());
    }

    // ==================== 删除 ====================

    @Transactional
    public void deleteDocument(String documentId) {
        DocumentEntity entity = requireDocument(documentId);
        // 1. 删除数据库 Chunk（级联由 DB FK 保证）
        chunkMapper.deleteByDocumentId(documentId);
        // 2. 删除向量（由 parseService 处理，这里只记录日志）
        // 3. 删除文件
        if (entity.getStoragePath() != null) {
            fileStorageService.delete(entity.getStoragePath());
        }
        // 4. 删除文档记录
        documentMapper.delete(documentId);
        log.info("Document deleted: id={}", documentId);
    }

    // ==================== 重试 ====================

    @Transactional
    public DocumentResponse retryParse(String documentId) {
        DocumentEntity entity = requireDocument(documentId);

        // 1. 校验 PDF 文件存在
        if (entity.getStoragePath() == null || !fileStorageService.exists(entity.getStoragePath())) {
            throw new BusinessException(ErrorCode.DOCUMENT_NOT_FOUND, "PDF 文件不存在");
        }

        // 2. 删除旧 Chunk
        chunkMapper.deleteByDocumentId(documentId);
        log.info("Old chunks deleted for retry: documentId={}", documentId);

        // 3. 状态改为 PARSING
        documentMapper.updateStatus(documentId, DocumentStatus.PARSING.name(), null);

        // 4. 重新异步解析
        parseService.parseAsync(documentId);
        log.info("Retry parse started: documentId={}", documentId);

        entity.setStatus(DocumentStatus.PARSING);
        entity.setErrorMessage(null);
        return DocumentResponse.from(entity);
    }

    // ==================== 内部方法 ====================

    private DocumentEntity requireDocument(String id) {
        DocumentEntity entity = documentMapper.findById(id);
        if (entity == null) {
            throw new BusinessException(ErrorCode.DOCUMENT_NOT_FOUND);
        }
        return entity;
    }

    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_FILE, "文件为空");
        }

        // 大小检查
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessException(ErrorCode.FILE_TOO_LARGE, "文件大小超过50MB限制");
        }

        // 文件头检查
        try {
            byte[] header = new byte[5];
            file.getInputStream().read(header);
            if (!java.util.Arrays.equals(java.util.Arrays.copyOf(header, 5), PDF_HEADER)) {
                throw new BusinessException(ErrorCode.INVALID_FILE, "文件格式不是PDF");
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.INVALID_FILE, "无法读取文件头");
        }

        // 扩展名检查
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".pdf")) {
            throw new BusinessException(ErrorCode.INVALID_FILE, "仅允许PDF文件");
        }

        // Content-Type 检查（可能被篡改，仅做辅助检查）
        String contentType = file.getContentType();
        if (contentType != null && !contentType.equalsIgnoreCase("application/pdf")) {
            log.warn("Unexpected content type: {} for file: {}", contentType, filename);
        }
    }
}
