package com.courseai.module.ai.controller;

import com.courseai.common.response.Result;
import com.courseai.module.ai.entity.KnowledgeDocument;
import com.courseai.module.ai.mapper.KnowledgeDocumentMapper;
import com.courseai.module.ai.parser.DocumentParserService;
import com.courseai.module.ai.rag.Bm25SearchService;
import com.courseai.module.ai.rag.VectorStoreService;
import com.courseai.security.utils.SecurityContextUtils;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import com.courseai.module.ai.rag.EmbeddingService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeDocumentMapper docMapper;
    private final DocumentParserService parserService;
    private final VectorStoreService vectorStoreService;
    private final Bm25SearchService bm25SearchService;
    @Value("${courseai.upload-dir:./uploads}")
    private String uploadDir;

    private final EmbeddingService embeddingService;

    @PostMapping("/upload")
    public Result<KnowledgeDocument> uploadDocument(@RequestParam("file") MultipartFile file,
                                                     @RequestParam Long courseId) {
        Long userId = SecurityContextUtils.getCurrentUserId();

        try {
            // 保存文件到本地
            String filename = UUID.randomUUID() + "_" + file.getOriginalFilename();
            Path knowledgeDir = Paths.get(uploadDir, "knowledge", courseId.toString());
            Files.createDirectories(knowledgeDir);
            Path filePath = knowledgeDir.resolve(filename);
            file.transferTo(filePath.toFile());
            String objectName = "/api/uploads/knowledge/" + courseId + "/" + filename;

            // 解析文档
            final String parsedText;
            String tempText = parserService.parsePdf(file);
            if (tempText.isEmpty()) {
                parsedText = "[二进制文件: " + file.getOriginalFilename() + "]";
            } else {
                parsedText = tempText;
            }

            // 保存记录
            KnowledgeDocument doc = new KnowledgeDocument();
            doc.setCourseId(courseId);
            doc.setFileName(file.getOriginalFilename());
            doc.setFileUrl(objectName);
            doc.setFileType(getFileType(file.getOriginalFilename()));
            doc.setFileSize(file.getSize());
            doc.setContent(parsedText.substring(0, Math.min(parsedText.length(), 10000)));
            doc.setStatus(0);
            docMapper.insert(doc);

            // 异步处理向量化
            final KnowledgeDocument finalDoc = doc;
            new Thread(() -> processDocument(finalDoc, parsedText)).start();

            return Result.success(doc);

        } catch (Exception e) {
            log.error("文档上传失败", e);
            return Result.error("文档上传失败: " + e.getMessage());
        }
    }

    @GetMapping("/list")
    public Result<List<KnowledgeDocument>> listDocuments(@RequestParam Long courseId) {
        return Result.success(docMapper.selectByCourseId(courseId));
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteDocument(@PathVariable Long id) {
        docMapper.deleteById(id);
        return Result.success();
    }

    private void processDocument(KnowledgeDocument doc, String text) {
        try {
            // 分块
            List<String> chunks = parserService.chunkText(text, 512, 64);
            doc.setChunkCount(chunks.size());

            // 向量化
            List<Long> docIds = new ArrayList<>();
            List<Long> courseIds = new ArrayList<>();
            List<List<Float>> embeddings = new ArrayList<>();

            for (int i = 0; i < chunks.size(); i++) {
                docIds.add(doc.getId());
                courseIds.add(doc.getCourseId());
                Embedding emb = embeddingService.embed(TextSegment.from(chunks.get(i))).content();
                embeddings.add(emb.vectorAsList());

                // 添加到BM25索引
                bm25SearchService.indexDocument(doc.getId() + "_" + i, chunks.get(i), doc.getCourseId(), doc.getId());
            }

            // 插入Milvus
            vectorStoreService.initCollection();
            List<String> vectorIds = vectorStoreService.insertVectors(docIds, courseIds, chunks, embeddings);

            doc.setVectorId(String.join(",", vectorIds));
            doc.setStatus(1);
            docMapper.updateById(doc);

            log.info("文档处理完成: {}, 分块数: {}", doc.getFileName(), chunks.size());
        } catch (Exception e) {
            log.error("文档处理失败: {}", doc.getFileName(), e);
            doc.setStatus(2);
            docMapper.updateById(doc);
        }
    }

    private String getFileType(String fileName) {
        if (fileName == null) return "unknown";
        String ext = fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase();
        return ext;
    }
}
