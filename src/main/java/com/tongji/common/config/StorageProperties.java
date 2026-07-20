package com.tongji.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "storage.local")
public class StorageProperties {
    /** 本地文件存储根目录，默认 ./data/documents */
    private String rootPath = "./data/documents";
}
