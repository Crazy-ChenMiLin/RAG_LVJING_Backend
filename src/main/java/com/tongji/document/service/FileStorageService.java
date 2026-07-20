package com.tongji.document.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件存储抽象接口，首版本地实现，后续可替换 MinIO。
 */
public interface FileStorageService {
    /** 保存上传文件，返回存储路径 */
    String save(MultipartFile file, String documentId);

    /** 根据存储路径加载文件资源 */
    Resource load(String storagePath);

    /** 删除文件 */
    void delete(String storagePath);

    /** 检查文件是否存在 */
    boolean exists(String storagePath);
}
