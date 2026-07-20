package com.tongji.document.service.impl;

import com.tongji.common.config.StorageProperties;
import com.tongji.common.exception.BusinessException;
import com.tongji.common.exception.ErrorCode;
import com.tongji.document.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

@Slf4j
@Service
@RequiredArgsConstructor
public class LocalFileStorageService implements FileStorageService {

    private final StorageProperties storageProperties;

    @Override
    public String save(MultipartFile file, String documentId) {
        try {
            Path rootPath = Paths.get(storageProperties.getRootPath()).toAbsolutePath().normalize();
            Files.createDirectories(rootPath);

            // 文件名使用 documentId + .pdf 扩展名，防止路径穿越
            String fileName = documentId + ".pdf";
            Path targetPath = rootPath.resolve(fileName).normalize();

            // 安全检查：确保目标路径在 rootPath 之下
            if (!targetPath.startsWith(rootPath)) {
                throw new BusinessException(ErrorCode.INVALID_FILE, "文件存储路径不安全");
            }

            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
            log.info("File saved: documentId={} path={}", documentId, targetPath);
            return targetPath.toString();
        } catch (BusinessException e) {
            throw e;
        } catch (IOException e) {
            log.error("Failed to save file: documentId={}", documentId, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "文件保存失败");
        }
    }

    @Override
    public Resource load(String storagePath) {
        Path path = Paths.get(storagePath);
        if (!Files.exists(path)) {
            throw new BusinessException(ErrorCode.DOCUMENT_NOT_FOUND, "文件不存在");
        }
        return new FileSystemResource(path);
    }

    @Override
    public void delete(String storagePath) {
        try {
            Path path = Paths.get(storagePath);
            Files.deleteIfExists(path);
            log.info("File deleted: {}", storagePath);
        } catch (IOException e) {
            log.warn("Failed to delete file: {}", storagePath, e);
        }
    }

    @Override
    public boolean exists(String storagePath) {
        return Files.exists(Paths.get(storagePath));
    }
}
