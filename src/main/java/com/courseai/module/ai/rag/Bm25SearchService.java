package com.courseai.module.ai.rag;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 简易BM25全文检索实现（无外部依赖）
 * 生产环境可替换为Elasticsearch BM25
 */
@Slf4j
@Service
public class Bm25SearchService {

    private static final double K1 = 1.5;
    private static final double B = 0.75;

    // 文档库: chunkId -> {text, courseId, docId}
    private final Map<String, Map<String, Object>> documents = new LinkedHashMap<>();
    // 词-> 文档频率
    private final Map<String, Integer> docFreq = new HashMap<>();
    private int totalDocs = 0;

    public synchronized void indexDocument(String chunkId, String text, Long courseId, Long docId) {
        Map<String, Object> doc = new HashMap<>();
        doc.put("chunkId", chunkId);
        doc.put("text", text);
        doc.put("courseId", courseId);
        doc.put("docId", docId);
        documents.put(chunkId, doc);

        Set<String> words = tokenize(text);
        for (String word : words) {
            docFreq.merge(word, 1, Integer::sum);
        }
        totalDocs++;
    }

    public List<Map<String, Object>> search(String query, Long courseId, int topK) {
        Set<String> queryWords = tokenize(query);
        double avgDocLen = documents.values().stream()
                .mapToDouble(d -> d.get("text").toString().length()).average().orElse(1.0);

        Map<String, Double> scores = new HashMap<>();
        for (Map.Entry<String, Map<String, Object>> entry : documents.entrySet()) {
            String chunkId = entry.getKey();
            Map<String, Object> doc = entry.getValue();
            Long docCourseId = (Long) doc.get("courseId");
            if (courseId != null && !courseId.equals(docCourseId)) continue;

            String text = doc.get("text").toString();
            double score = 0;
            for (String word : queryWords) {
                int tf = countTerm(text, word);
                if (tf == 0) continue;
                int df = docFreq.getOrDefault(word, 0);
                double idf = Math.log((totalDocs - df + 0.5) / (df + 0.5) + 1);
                double docLen = text.length();
                score += idf * (tf * (K1 + 1)) / (tf + K1 * (1 - B + B * docLen / avgDocLen));
            }
            if (score > 0) scores.put(chunkId, score);
        }

        return scores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(topK)
                .map(e -> {
                    Map<String, Object> doc = documents.get(e.getKey());
                    Map<String, Object> result = new HashMap<>();
                    result.put("chunkId", e.getKey());
                    result.put("score", e.getValue());
                    result.put("text", doc.get("text"));
                    result.put("courseId", doc.get("courseId"));
                    result.put("docId", doc.get("docId"));
                    return result;
                })
                .collect(Collectors.toList());
    }

    private Set<String> tokenize(String text) {
        if (StrUtil.isBlank(text)) return Collections.emptySet();
        Set<String> tokens = new HashSet<>();
        // 中文按字切分, 英文按空格
        StringBuilder current = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (Character.isLetterOrDigit(c)) {
                current.append(c);
            } else {
                if (current.length() > 0) {
                    tokens.add(current.toString().toLowerCase());
                    current.setLength(0);
                }
                if (isChinese(c)) tokens.add(String.valueOf(c));
            }
        }
        if (current.length() > 0) tokens.add(current.toString().toLowerCase());
        return tokens;
    }

    private boolean isChinese(char c) {
        return Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN;
    }

    private int countTerm(String text, String term) {
        int count = 0, idx = 0;
        while ((idx = text.indexOf(term, idx)) != -1) { count++; idx += term.length(); }
        return count;
    }
}
