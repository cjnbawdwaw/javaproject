package com.courseai.module.ai.rag;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Slf4j
@Service
public class EmbeddingService implements EmbeddingModel {

    private final EmbeddingModel delegate;
    private final boolean useOpenAi;

    public EmbeddingService(
            @Value("${ai.llm.api-key}") String apiKey,
            @Value("${ai.llm.base-url}") String baseUrl,
            @Value("${ai.llm.embedding-model:text-embedding-3-small}") String embeddingModel) {
        if (apiKey != null && !apiKey.isEmpty() && !apiKey.startsWith("sk-your")) {
            this.delegate = OpenAiEmbeddingModel.builder()
                    .apiKey(apiKey)
                    .baseUrl(baseUrl)
                    .modelName(embeddingModel)
                    .timeout(Duration.ofSeconds(30))
                    .build();
            this.useOpenAi = true;
            log.info("EmbeddingService: using OpenAI embedding model");
        } else {
            this.delegate = null;
            this.useOpenAi = false;
            log.warn("EmbeddingService: using random placeholder vectors (no API key configured)");
        }
    }

    @Override
    public dev.langchain4j.model.output.Response<Embedding> embed(TextSegment textSegment) {
        if (useOpenAi && delegate != null) {
            return delegate.embed(textSegment);
        }
        return new dev.langchain4j.model.output.Response<>(randomEmbedding());
    }

    @Override
    public dev.langchain4j.model.output.Response<List<Embedding>> embedAll(List<TextSegment> list) {
        if (useOpenAi && delegate != null) {
            return delegate.embedAll(list);
        }
        List<Embedding> embeddings = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            embeddings.add(randomEmbedding());
        }
        return new dev.langchain4j.model.output.Response<>(embeddings);
    }

    private Embedding randomEmbedding() {
        Random rnd = new Random();
        float[] vec = new float[1536];
        for (int i = 0; i < vec.length; i++) {
            vec[i] = rnd.nextFloat() * 2 - 1;
        }
        return Embedding.from(vec);
    }
}
