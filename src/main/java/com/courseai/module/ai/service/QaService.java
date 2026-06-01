package com.courseai.module.ai.service;

import com.courseai.module.ai.entity.QaConversation;
import com.courseai.module.ai.entity.QaMessage;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

public interface QaService {

    QaConversation createConversation(Long userId, Long courseId, String title);

    List<QaConversation> getConversations(Long userId, Long courseId);

    List<QaMessage> getMessages(Long conversationId);

    SseEmitter streamChat(Long userId, Long conversationId, Long courseId, String question);

    String chatSync(Long userId, Long conversationId, Long courseId, String question);

    void deleteConversation(Long conversationId, Long userId);

    Map<String, Object> getAnswerWithSources(String question, Long courseId);
}
