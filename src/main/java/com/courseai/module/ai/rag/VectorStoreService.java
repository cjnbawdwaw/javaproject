package com.courseai.module.ai.rag;

import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.DataType;
import io.milvus.param.MetricType;
import io.milvus.param.R;
import io.milvus.param.RpcStatus;
import io.milvus.param.collection.*;
import io.milvus.param.dml.InsertParam;
import io.milvus.param.dml.SearchParam;
import io.milvus.param.index.CreateIndexParam;
import io.milvus.response.SearchResultsWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Lazy
public class VectorStoreService {

    private final MilvusServiceClient milvusClient;

    @Value("${milvus.index-type}")
    private String indexType;

    @Value("${milvus.metric-type}")
    private String metricType;

    private static final String COLLECTION_NAME = "courseai_knowledge";
    private static final int DIMENSION = 1536;
    private volatile boolean initialized = false;

    public synchronized void initCollection() {
        if (initialized) return;
        try {
            HasCollectionParam hasParam = HasCollectionParam.newBuilder()
                    .withCollectionName(COLLECTION_NAME).build();
            R<Boolean> hasResp = milvusClient.hasCollection(hasParam);
            if (hasResp.getData() != null && hasResp.getData()) {
                initialized = true;
                return;
            }

            List<FieldType> fields = new ArrayList<>();
            fields.add(FieldType.newBuilder().withName("id").withDataType(DataType.Int64)
                    .withPrimaryKey(true).withAutoID(true).build());
            fields.add(FieldType.newBuilder().withName("doc_id").withDataType(DataType.Int64).build());
            fields.add(FieldType.newBuilder().withName("course_id").withDataType(DataType.Int64).build());
            fields.add(FieldType.newBuilder().withName("text").withDataType(DataType.VarChar).withMaxLength(65535).build());
            fields.add(FieldType.newBuilder().withName("embedding").withDataType(DataType.FloatVector).withDimension(DIMENSION).build());

            CreateCollectionParam createParam = CreateCollectionParam.newBuilder()
                    .withCollectionName(COLLECTION_NAME).withFieldTypes(fields).build();
            milvusClient.createCollection(createParam);

            CreateIndexParam indexParam = CreateIndexParam.newBuilder()
                    .withCollectionName(COLLECTION_NAME).withFieldName("embedding")
                    .withIndexType(io.milvus.param.IndexType.IVF_FLAT)
                    .withMetricType(MetricType.IP).withExtraParam("{\"nlist\": 2048}").build();
            milvusClient.createIndex(indexParam);

            milvusClient.loadCollection(LoadCollectionParam.newBuilder()
                    .withCollectionName(COLLECTION_NAME).build());

            initialized = true;
            log.info("Milvus collection initialized: {}", COLLECTION_NAME);
        } catch (Exception e) {
            log.error("Failed to initialize Milvus collection: {}", e.getMessage());
        }
    }

    public List<String> insertVectors(List<Long> docIds, List<Long> courseIds,
                                       List<String> texts, List<List<Float>> embeddings) {
        if (!initialized) initCollection();
        try {
            int rows = texts.size();
            List<InsertParam.Field> fields = new ArrayList<>();
            fields.add(new InsertParam.Field("doc_id", new ArrayList<>(docIds)));
            fields.add(new InsertParam.Field("course_id", new ArrayList<>(courseIds)));
            fields.add(new InsertParam.Field("text", new ArrayList<>(texts)));
            fields.add(new InsertParam.Field("embedding", new ArrayList<>(embeddings)));

            InsertParam insertParam = InsertParam.newBuilder()
                    .withCollectionName(COLLECTION_NAME).withFields(fields).build();
            @SuppressWarnings("rawtypes")
            R resp = milvusClient.insert(insertParam);
            log.info("Inserted {} vectors to Milvus", rows);
            List<String> ids = new ArrayList<>();
            for (int i = 0; i < rows; i++) ids.add(String.valueOf(docIds.get(i) + "_" + i));
            return ids;
        } catch (Exception e) {
            log.error("Insert vectors failed: {}", e.getMessage());
        }
        return Collections.emptyList();
    }

    public List<Map<String, Object>> search(List<Float> queryVector, Long courseId, int topK) {
        if (!initialized) initCollection();
        try {
            List<String> outFields = Arrays.asList("id", "doc_id", "course_id", "text");
            SearchParam.Builder builder = SearchParam.newBuilder()
                    .withCollectionName(COLLECTION_NAME)
                    .withMetricType(MetricType.IP)
                    .withOutFields(outFields).withTopK(topK)
                    .withVectors(Collections.singletonList(new ArrayList<>(queryVector)))
                    .withVectorFieldName("embedding").withParams("{\"nprobe\": 64}");
            if (courseId != null) {
                builder.withExpr("course_id == " + courseId);
            }
            R<io.milvus.grpc.SearchResults> resp = milvusClient.search(builder.build());
            if (resp.getStatus() != 0 || resp.getData() == null) return Collections.emptyList();

            SearchResultsWrapper wrapper = new SearchResultsWrapper(resp.getData().getResults());
            List<Map<String, Object>> results = new ArrayList<>();
            for (int i = 0; i < wrapper.getRowRecords().size(); i++) {
                Map<String, Object> map = new HashMap<>();
                try {
                    List<?> idScores = wrapper.getIDScore(i);
                    if (idScores != null && !idScores.isEmpty()) {
                        Object first = idScores.get(0);
                        map.put("score", first.toString());
                    }
                } catch (Exception e) {
                    map.put("score", 0.0);
                }
                try { map.put("text", wrapper.getFieldData("text", i)); } catch (Exception e) {
                    map.put("text", "");
                }
                results.add(map);
            }
            return results;
        } catch (Exception e) {
            log.warn("Vector search failed (Milvus may not be ready): {}", e.getMessage());
            return Collections.emptyList();
        }
    }
}
