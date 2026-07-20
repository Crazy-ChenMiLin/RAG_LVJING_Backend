package com.tongji.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "rag")
public class RagProperties {

    private Chunk chunk = new Chunk();
    private Retrieval retrieval = new Retrieval();
    private Rerank rerank = new Rerank();

    @Data
    public static class Chunk {
        private int maxSize = 800;
        private int overlap = 100;
    }

    @Data
    public static class Retrieval {
        private int topK = 5;
        private double similarityThreshold = 0.30;
        private boolean bm25Enabled = false;
        private boolean rerankEnabled = false;
        private boolean graphEnabled = false;
    }

    @Data
    public static class Rerank {
        private boolean enabled = false;
        private String baseUrl;
        private String apiKey;
        private String model;
        private String path;
    }
}
