package com.courseai.module.learning.mq;

import cn.hutool.json.JSONUtil;
import com.courseai.common.constant.Constants;
import com.courseai.common.utils.RedisUtils;
import com.courseai.module.learning.entity.LearningProgress;
import com.courseai.module.learning.entity.LearningRecord;
import com.courseai.module.learning.mapper.LearningProgressMapper;
import com.courseai.module.learning.mapper.LearningRecordMapper;
import com.courseai.module.points.service.PointsService;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class LearningProgressConsumer {

    private final LearningProgressMapper progressMapper;
    private final LearningRecordMapper recordMapper;
    private final PointsService pointsService;
    private final RedisUtils redisUtils;

    @RabbitListener(queues = Constants.MQ_QUEUE_PROGRESS)
    public void handleProgress(Map<String, Object> data, Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            Long userId = Long.valueOf(data.get("userId").toString());
            Long courseId = Long.valueOf(data.get("courseId").toString());
            Long chapterId = Long.valueOf(data.get("chapterId").toString());
            Integer currentTime = Integer.valueOf(data.get("currentTime").toString());
            Integer progress = Integer.valueOf(data.get("progress").toString());

            // 更新或插入进度
            boolean isNewCompletion = false;
            LearningProgress lp = progressMapper.selectByUserCourseChapter(userId, courseId, chapterId);
            if (lp == null) {
                lp = new LearningProgress();
                lp.setUserId(userId);
                lp.setCourseId(courseId);
                lp.setChapterId(chapterId);
                lp.setCurrentTime(currentTime);
                lp.setProgress(progress);
                lp.setStatus(progress >= 90 ? 2 : 1); // >=90% 算完成
                progressMapper.insert(lp);
                isNewCompletion = (lp.getStatus() == 2);
            } else {
                lp.setCurrentTime(currentTime);
                lp.setProgress(Math.max(lp.getProgress(), progress));
                boolean wasNotCompleted = (lp.getStatus() != 2);
                lp.setStatus(progress >= 90 ? 2 : lp.getStatus());
                progressMapper.updateById(lp);
                isNewCompletion = wasNotCompleted && (lp.getStatus() == 2);
            }

            // 章节首次完成发放积分（Redis防重复）
            if (isNewCompletion) {
                String chapterDoneKey = Constants.REDIS_PREFIX + "points:chapter:" + userId + ":" + chapterId;
                if (Boolean.TRUE.equals(redisUtils.setIfAbsent(chapterDoneKey, "1", 30, TimeUnit.DAYS))) {
                    pointsService.changePoints(userId, 2, 3,
                            "完成章节: " + chapterId,
                            String.valueOf(chapterId));
                }
            }

            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("处理学习进度消息失败", e);
            channel.basicNack(deliveryTag, false, false);
        }
    }

    @RabbitListener(queues = Constants.MQ_QUEUE_RECORD)
    public void handleRecord(Map<String, Object> data, Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            Long userId = Long.valueOf(data.get("userId").toString());
            Long courseId = Long.valueOf(data.get("courseId").toString());
            Long chapterId = Long.valueOf(data.get("chapterId").toString());
            Integer studyTime = Integer.valueOf(data.getOrDefault("studyTime", "0").toString());
            Integer currentTime = Integer.valueOf(data.get("currentTime").toString());

            if (studyTime > 0) {
                LearningRecord record = new LearningRecord();
                record.setUserId(userId);
                record.setCourseId(courseId);
                record.setChapterId(chapterId);
                record.setStudyTime(studyTime);
                record.setStartTime(LocalDateTime.now().minusSeconds(studyTime));
                record.setEndTime(LocalDateTime.now());
                record.setStatus(1);
                recordMapper.insert(record);
            }

            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("处理学习记录消息失败", e);
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
