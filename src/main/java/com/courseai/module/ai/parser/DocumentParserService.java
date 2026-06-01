package com.courseai.module.ai.parser;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@Slf4j
@Service
public class DocumentParserService {

    public String parsePdf(MultipartFile file) {
        try {
            Path tempFile = Files.createTempFile("courseai_", ".pdf");
            file.transferTo(tempFile.toFile());

            try (var pdfDoc = Loader.loadPDF(tempFile.toFile())) {
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setSortByPosition(true);
                String text = stripper.getText(pdfDoc);
                Files.deleteIfExists(tempFile);
                return text;
            }
        } catch (IOException e) {
            log.error("PDF解析失败", e);
            return "";
        }
    }

    public String parsePdf(File file) {
        try {
            try (var pdfDoc = Loader.loadPDF(file)) {
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setSortByPosition(true);
                return stripper.getText(pdfDoc);
            }
        } catch (IOException e) {
            log.error("PDF解析失败: {}", file.getName(), e);
            return "";
        }
    }

    /**
     * 文本分块（滑动窗口）
     */
    public List<String> chunkText(String text, int chunkSize, int overlap) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.isEmpty()) return chunks;

        // 先按段落分割
        String[] paragraphs = text.split("\n\n|\r\n\r\n");

        StringBuilder current = new StringBuilder();
        for (String para : paragraphs) {
            String trimmed = para.trim();
            if (trimmed.isEmpty()) continue;

            if (current.length() + trimmed.length() > chunkSize && current.length() > 0) {
                chunks.add(current.toString().trim());
                // 滑动窗口overlap
                if (overlap > 0 && current.length() > overlap) {
                    String overlapText = current.substring(current.length() - overlap);
                    current = new StringBuilder(overlapText + "\n" + trimmed);
                } else {
                    current = new StringBuilder(trimmed);
                }
            } else {
                if (current.length() > 0) current.append("\n");
                current.append(trimmed);
            }
        }
        if (current.length() > 0) {
            chunks.add(current.toString().trim());
        }
        return chunks;
    }

    /**
     * 尝试OCR识别图片中的文字
     */
    /* OCR依赖tesseract环境，此处保留接口
    public String ocrImage(File imageFile) {
        try {
            ITesseract tesseract = new Tesseract();
            tesseract.setLanguage("chi_sim+eng");
            return tesseract.doOCR(imageFile);
        } catch (TesseractException e) {
            log.error("OCR识别失败", e);
            return "";
        }
    }
    */
}
