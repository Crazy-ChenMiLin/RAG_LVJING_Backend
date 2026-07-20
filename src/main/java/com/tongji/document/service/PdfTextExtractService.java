package com.tongji.document.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 使用 Apache PDFBox 按页抽取 PDF 文本。
 */
@Slf4j
@Service
public class PdfTextExtractService {

    /**
     * 按页提取文本，返回每页的文本内容列表（索引 0 = 第 1 页）。
     */
    public List<String> extractByPage(String filePath) throws IOException {
        File file = new File(filePath);
        if (!file.exists()) {
            throw new IOException("PDF 文件不存在: " + filePath);
        }

        List<String> pages = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(file)) {
            int totalPages = document.getNumberOfPages();
            log.info("PDF total pages: {} path={}", totalPages, filePath);

            for (int i = 0; i < totalPages; i++) {
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setStartPage(i + 1);
                stripper.setEndPage(i + 1);
                stripper.setSortByPosition(true);
                String pageText = stripper.getText(document);
                pages.add(pageText != null ? pageText : "");
            }
        }
        return pages;
    }

    /**
     * 提取 PDF 总页数（不读取全部文本，快速获取）。
     */
    public int getPageCount(String filePath) throws IOException {
        try (PDDocument document = Loader.loadPDF(new File(filePath))) {
            return document.getNumberOfPages();
        }
    }
}
