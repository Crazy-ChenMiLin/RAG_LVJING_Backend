package com.tongji.document.api;

import com.tongji.common.api.ApiResponse;
import com.tongji.document.api.dto.DocumentResponse;
import com.tongji.document.api.dto.DocumentStatusResponse;
import com.tongji.document.service.DocumentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    /** GET /api/documents — 文档列表 */
    @GetMapping
    public ApiResponse<List<DocumentResponse>> listDocuments() {
        return ApiResponse.success(documentService.listDocuments());
    }

    /** POST /api/documents — 上传 PDF（字段名: file） */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<DocumentResponse> upload(@RequestParam("file") MultipartFile file) {
        return ApiResponse.success(documentService.upload(file));
    }

    /** GET /api/documents/{id} — 文档详情 */
    @GetMapping("/{id}")
    public ApiResponse<DocumentResponse> detail(@PathVariable("id") String id) {
        return ApiResponse.success(documentService.getDocument(id));
    }

    /** GET /api/documents/{id}/file — 获取 PDF 文件流 */
    @GetMapping("/{id}/file")
    public ResponseEntity<Resource> getFile(@PathVariable("id") String id) {
        Resource resource = documentService.getFile(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"document.pdf\"")
                .body(resource);
    }

    /** DELETE /api/documents/{id} — 删除文档 */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") String id) {
        documentService.deleteDocument(id);
        return ApiResponse.success(null);
    }

    /** GET /api/documents/{id}/status — 查询解析状态 */
    @GetMapping("/{id}/status")
    public ApiResponse<DocumentStatusResponse> status(@PathVariable("id") String id) {
        return ApiResponse.success(documentService.getStatus(id));
    }

    /** POST /api/documents/{id}/retry — 重试解析 */
    @PostMapping("/{id}/retry")
    public ApiResponse<DocumentResponse> retry(@PathVariable("id") String id) {
        return ApiResponse.success(documentService.retryParse(id));
    }
}
