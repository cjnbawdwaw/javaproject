package com.courseai.module.ai.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;

@Slf4j
@Service
public class RagClient {

    private final String baseUrl;
    private final String authToken;
    private final ObjectMapper mapper = new ObjectMapper();

    public RagClient(@Value("${rag.endpoint:http://localhost:8000/api}") String baseUrl,
                     @Value("${rag.username:admin}") String username,
                     @Value("${rag.password:Admin@123456}") String password) {
        this.baseUrl = baseUrl;
        this.authToken = login(username, password);
    }

    private String login(String username, String password) {
        try {
            String body = mapper.writeValueAsString(Map.of("username", username, "password", password));
            HttpURLConnection conn = (HttpURLConnection) URI.create(baseUrl + "/auth/login").toURL().openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }
            JsonNode resp = mapper.readTree(conn.getInputStream());
            String token = resp.path("access_token").asText("");
            log.info("RAGproject logged in, token: {}", token.isEmpty() ? "NONE" : token.substring(0, Math.min(20, token.length())) + "...");
            return token;
        } catch (Exception e) {
            log.error("RAGproject login failed: {}", e.getMessage());
            return "";
        }
    }

    private Map<String, String> authHeaders() {
        if (authToken.isEmpty()) return Map.of();
        return Map.of("Authorization", "Bearer " + authToken);
    }

    public String askSync(String question, int conversationId) {
        try {
            String body = mapper.writeValueAsString(Map.of("question", question, "conversation_id", conversationId));
            JsonNode resp = post("/qa/ask", body);
            return resp.path("answer").asText("");
        } catch (Exception e) {
            log.error("RAG askSync failed", e);
            return "问答服务暂时不可用";
        }
    }

    public void askStream(String question, int conversationId, Consumer<String> onToken, Runnable onDone) {
        try {
            String body = mapper.writeValueAsString(Map.of("question", question, "conversation_id", conversationId));
            streamPost("/qa/ask-stream", body, onToken, onDone);
        } catch (Exception e) {
            log.error("RAG askStream failed", e);
            onToken.accept("问答服务暂时不可用");
            onDone.run();
        }
    }

    // ==================== HTTP helpers ====================

    private JsonNode post(String path, String body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) URI.create(baseUrl + path).toURL().openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        authHeaders().forEach(conn::setRequestProperty);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }
        if (conn.getResponseCode() >= 400) return mapper.createObjectNode();
        return mapper.readTree(conn.getInputStream());
    }

    private void streamPost(String path, String body, Consumer<String> onToken, Runnable onDone) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) URI.create(baseUrl + path).toURL().openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        authHeaders().forEach(conn::setRequestProperty);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            char[] buf = new char[256];
            int n;
            while ((n = reader.read(buf)) != -1) {
                onToken.accept(new String(buf, 0, n));
            }
        }
        onDone.run();
    }
}
