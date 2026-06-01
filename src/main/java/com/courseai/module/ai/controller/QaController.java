package com.courseai.module.ai.controller;

import com.courseai.common.response.Result;
import com.courseai.module.ai.entity.QaConversation;
import com.courseai.module.ai.entity.QaMessage;
import com.courseai.module.ai.service.QaService;
import com.courseai.security.utils.SecurityContextUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Slf4j
@RestController
@RequestMapping("/qa")
@RequiredArgsConstructor
public class QaController {

    private final QaService qaService;
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${rag.endpoint:http://localhost:8000/api}")
    private String ragEndpoint;

    @PostMapping("/conversation")
    public Result<QaConversation> createConversation(@RequestParam(required = false) Long courseId,
                                                      @RequestParam(defaultValue = "新对话") String title) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(qaService.createConversation(userId, courseId, title));
    }

    @GetMapping("/conversations")
    public Result<List<QaConversation>> getConversations(@RequestParam(required = false) Long courseId) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(qaService.getConversations(userId, courseId));
    }

    @GetMapping("/messages/{conversationId}")
    public Result<List<QaMessage>> getMessages(@PathVariable Long conversationId) {
        return Result.success(qaService.getMessages(conversationId));
    }

    @DeleteMapping("/conversation/{id}")
    public Result<Void> deleteConversation(@PathVariable Long id) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        qaService.deleteConversation(id, userId);
        return Result.success();
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(@RequestParam Long conversationId,
                                  @RequestParam(required = false) Long courseId,
                                  @RequestParam String question) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return qaService.streamChat(userId, conversationId, courseId, question);
    }

    @PostMapping("/chat")
    public Result<String> chat(@RequestParam Long conversationId,
                                @RequestParam(required = false) Long courseId,
                                @RequestParam String question) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(qaService.chatSync(userId, conversationId, courseId, question));
    }

    @GetMapping("/sources")
    public Result<Map<String, Object>> getSources(@RequestParam String question,
                                                   @RequestParam(required = false) Long courseId) {
        return Result.success(qaService.getAnswerWithSources(question, courseId));
    }

    /**
     * 获取RAGproject配置：URL + 自动登录token
     * CourseAI管理员 → RAGproject admin 权限
     * CourseAI普通用户 → RAGproject 共享用户权限
     */
    @GetMapping("/rag-config")
    public Result<Map<String, Object>> ragConfig() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }

        // 判断是否CourseAI管理员
        boolean isAdmin = false;
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth != null) {
            isAdmin = auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        }

        String ragUsername = isAdmin ? "admin" : "courseai_user";
        String ragPassword = isAdmin ? "Admin@123456" : "courseai123";

        try {
            String body = mapper.writeValueAsString(Map.of("username", ragUsername, "password", ragPassword));
            HttpURLConnection conn = (HttpURLConnection) URI.create(ragEndpoint + "/auth/login").toURL().openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }
            JsonNode resp = mapper.readTree(conn.getInputStream());
            String token = resp.path("access_token").asText("");

            Map<String, Object> result = new HashMap<>();
            result.put("ragUrl", ragEndpoint.replace("/api", ""));
            result.put("token", token);
            return Result.success(result);
        } catch (Exception e) {
            log.error("RAG config failed", e);
            return Result.error("RAG服务连接失败");
        }
    }
}
