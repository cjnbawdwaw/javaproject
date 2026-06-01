package com.courseai.module.ai.service.impl;

import cn.hutool.json.JSONUtil;
import com.courseai.common.exception.BusinessException;
import com.courseai.common.response.ResultCode;
import com.courseai.module.ai.entity.QaConversation;
import com.courseai.module.ai.entity.QaMessage;
import com.courseai.module.ai.mapper.QaConversationMapper;
import com.courseai.module.ai.mapper.QaMessageMapper;
import com.courseai.module.ai.rag.RagClient;
import com.courseai.module.ai.service.QaService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class QaServiceImpl implements QaService {

    private final QaConversationMapper conversationMapper;
    private final QaMessageMapper messageMapper;
    private final RagClient ragClient;

    private final Set<String> streamingUsers = ConcurrentHashMap.newKeySet();

    public QaServiceImpl(QaConversationMapper conversationMapper,
                         QaMessageMapper messageMapper,
                         RagClient ragClient) {
        this.conversationMapper = conversationMapper;
        this.messageMapper = messageMapper;
        this.ragClient = ragClient;
    }

    @Override
    @Transactional
    public QaConversation createConversation(Long userId, Long courseId, String title) {
        QaConversation conv = new QaConversation();
        conv.setUserId(userId);
        conv.setCourseId(courseId);
        conv.setTitle(title != null ? title : "新对话");
        conv.setMessageCount(0);
        conversationMapper.insert(conv);
        return conv;
    }

    @Override
    public List<QaConversation> getConversations(Long userId, Long courseId) {
        return conversationMapper.selectByUserAndCourse(userId, courseId);
    }

    @Override
    public List<QaMessage> getMessages(Long conversationId) {
        return messageMapper.selectByConversationId(conversationId);
    }

    @Override
    public SseEmitter streamChat(Long userId, Long conversationId, Long courseId, String question) {
        String userKey = userId.toString();
        if (!streamingUsers.add(userKey)) {
            throw new BusinessException(ResultCode.TOO_MANY_REQUESTS, "请等待上一个回答完成");
        }

        SseEmitter emitter = new SseEmitter(300000L);

        // 保存用户问题
        QaMessage userMsg = new QaMessage();
        userMsg.setConversationId(conversationId);
        userMsg.setUserId(userId);
        userMsg.setRole("user");
        userMsg.setContent(question);
        messageMapper.insert(userMsg);

        // 调用 RAGproject 流式接口
        StringBuilder fullAnswer = new StringBuilder();
        ragClient.askStream(question, conversationId.intValue(),
                token -> {
                    fullAnswer.append(token);
                    try {
                        Map<String, Object> data = new HashMap<>();
                        data.put("type", "token");
                        data.put("content", token);
                        emitter.send(SseEmitter.event().name("message").data(JSONUtil.toJsonStr(data)));
                    } catch (IOException e) {
                        log.error("SSE send error", e);
                    }
                },
                () -> {
                    // 保存AI回答
                    QaMessage aiMsg = new QaMessage();
                    aiMsg.setConversationId(conversationId);
                    aiMsg.setUserId(userId);
                    aiMsg.setRole("assistant");
                    aiMsg.setContent(fullAnswer.toString());
                    messageMapper.insert(aiMsg);

                    QaConversation conv = conversationMapper.selectById(conversationId);
                    if (conv != null) {
                        conv.setMessageCount(conv.getMessageCount() + 2);
                        conversationMapper.updateById(conv);
                    }

                    Map<String, Object> done = new HashMap<>();
                    done.put("type", "done");
                    done.put("messageId", aiMsg.getId());
                    try {
                        emitter.send(SseEmitter.event().name("message").data(JSONUtil.toJsonStr(done)));
                        emitter.complete();
                    } catch (IOException e) {
                        log.error("SSE done error", e);
                    }
                    streamingUsers.remove(userKey);
                }
        );

        return emitter;
    }

    @Override
    @Transactional
    public String chatSync(Long userId, Long conversationId, Long courseId, String question) {
        QaMessage userMsg = new QaMessage();
        userMsg.setConversationId(conversationId);
        userMsg.setUserId(userId);
        userMsg.setRole("user");
        userMsg.setContent(question);
        messageMapper.insert(userMsg);

        // 调用 RAGproject 同步问答
        String answer = ragClient.askSync(question, conversationId.intValue());

        QaMessage aiMsg = new QaMessage();
        aiMsg.setConversationId(conversationId);
        aiMsg.setUserId(userId);
        aiMsg.setRole("assistant");
        aiMsg.setContent(answer);
        messageMapper.insert(aiMsg);

        return answer;
    }

    @Override
    public Map<String, Object> getAnswerWithSources(String question, Long courseId) {
        String answer = ragClient.askSync(question, 0);
        Map<String, Object> result = new HashMap<>();
        result.put("answer", answer);
        result.put("question", question);
        return result;
    }

    @Override
    public void deleteConversation(Long conversationId, Long userId) {
        QaConversation conv = conversationMapper.selectById(conversationId);
        if (conv == null || !conv.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        conversationMapper.deleteById(conversationId);
        messageMapper.deleteByConversationId(conversationId);
    }
}
