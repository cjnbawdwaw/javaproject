package com.courseai.module.learning.service.impl;

import cn.hutool.json.JSONUtil;
import com.courseai.common.constant.Constants;
import com.courseai.common.exception.BusinessException;
import com.courseai.common.response.ResultCode;
import com.courseai.common.utils.RedisUtils;
import com.courseai.module.learning.dto.SaveProgressDTO;
import com.courseai.module.learning.entity.LearningProgress;
import com.courseai.module.learning.entity.LearningRecord;
import com.courseai.module.learning.mapper.LearningProgressMapper;
import com.courseai.module.learning.mapper.LearningRecordMapper;
import com.courseai.module.learning.service.LearningService;
import com.courseai.module.points.service.PointsService;
import com.courseai.module.user.entity.User;
import com.courseai.module.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LearningServiceImpl implements LearningService {

    private final RedisUtils redisUtils;
    private final RabbitTemplate rabbitTemplate;
    private final LearningProgressMapper progressMapper;
    private final LearningRecordMapper recordMapper;
    private final UserMapper userMapper;
    private final PointsService pointsService;

    @Override
    public void saveProgress(Long userId, SaveProgressDTO dto) {
        // 计算进度百分比
        int progress = dto.getDuration() != null && dto.getDuration() > 0
                ? Math.min(100, dto.getCurrentTime() * 100 / dto.getDuration())
                : 0;

        // 先写Redis缓存
        String cacheKey = Constants.LEARNING_PROGRESS + userId + ":" + dto.getCourseId() + ":" + dto.getChapterId();
        Map<String, Object> progressMap = new HashMap<>();
        progressMap.put("userId", userId);
        progressMap.put("courseId", dto.getCourseId());
        progressMap.put("chapterId", dto.getChapterId());
        progressMap.put("currentTime", dto.getCurrentTime());
        progressMap.put("progress", progress);
        progressMap.put("timestamp", System.currentTimeMillis());

        redisUtils.hSetAll(cacheKey, progressMap);
        redisUtils.expire(cacheKey, 2, TimeUnit.HOURS);

        // MQ异步持久化到数据库：同时发到进度队列和记录队列
        progressMap.put("studyTime", dto.getStudyTime() != null ? dto.getStudyTime() : 0);
        rabbitTemplate.convertAndSend(
                Constants.MQ_EXCHANGE_LEARNING,
                Constants.MQ_ROUTING_KEY_PROGRESS,
                progressMap
        );
        // 写入学习记录（只要有播放位置就记录）
        if (dto.getCurrentTime() > 0) {
            progressMap.putIfAbsent("studyTime", 30); // B站视频无法统计时长，默认30秒
            rabbitTemplate.convertAndSend(
                    Constants.MQ_EXCHANGE_LEARNING,
                    Constants.MQ_ROUTING_KEY_RECORD,
                    progressMap
            );
        }

        // 更新学习排行榜 ZSet
        int studySeconds = dto.getStudyTime() != null ? dto.getStudyTime() : 0;
        if (studySeconds > 0) {
            String todayKey = Constants.LEARNING_RANKING + ":" + LocalDate.now().format(DateTimeFormatter.ISO_DATE);
            redisUtils.zIncrementScore(todayKey, userId.toString(), studySeconds);
            redisUtils.expire(todayKey, 2, TimeUnit.DAYS);
        }
    }

    @Override
    public Map<String, Object> getProgress(Long userId, Long courseId) {
        List<LearningProgress> progresses = progressMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<LearningProgress>()
                        .eq(LearningProgress::getUserId, userId)
                        .eq(LearningProgress::getCourseId, courseId)
        );

        int completed = (int) progresses.stream().filter(p -> p.getStatus() == 2).count();
        int total = progresses.size();
        int overallProgress = total > 0 ? completed * 100 / total : 0;

        Map<String, Object> result = new HashMap<>();
        result.put("courseId", courseId);
        result.put("progress", overallProgress);
        result.put("completedChapters", completed);
        result.put("totalChapters", total);
        result.put("chapterProgresses", progresses);
        return result;
    }

    @Override
    public Map<String, Object> getChapterProgress(Long userId, Long courseId, Long chapterId) {
        // 先从Redis获取
        String cacheKey = Constants.LEARNING_PROGRESS + userId + ":" + courseId + ":" + chapterId;
        Map<Object, Object> cached = redisUtils.hGetAll(cacheKey);

        if (!cached.isEmpty()) {
            Map<String, Object> result = new HashMap<>();
            cached.forEach((k, v) -> result.put(k.toString(), v));
            return result;
        }

        // 从数据库获取
        LearningProgress progress = progressMapper.selectByUserCourseChapter(userId, courseId, chapterId);
        if (progress == null) {
            Map<String, Object> empty = new HashMap<>();
            empty.put("currentTime", 0);
            empty.put("progress", 0);
            return empty;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("currentTime", progress.getCurrentTime());
        result.put("progress", progress.getProgress());
        result.put("status", progress.getStatus());

        // 回写缓存
        redisUtils.hSetAll(cacheKey, result);
        redisUtils.expire(cacheKey, 2, TimeUnit.HOURS);

        return result;
    }

    @Override
    public Map<String, Object> checkIn(Long userId) {
        LocalDate today = LocalDate.now();
        String key = Constants.CHECK_IN_BITMAP + userId + ":" + today.getYear();
        long offset = today.getDayOfYear() - 1;

        if (Boolean.TRUE.equals(redisUtils.getBit(key, offset))) {
            throw new BusinessException(ResultCode.CHECK_IN_REPEAT);
        }

        redisUtils.setBit(key, offset, true);

        // 更新连续签到天数
        int continuousDays = calcContinuousDays(userId, today);
        User user = userMapper.selectById(userId);
        if (user != null) {
            user.setContinuousCheckInDays(continuousDays);
            userMapper.updateById(user);
        }

        // 发放签到积分：基础5分 + 连续签到奖励(每天2分，上限15分)
        int basePoints = 5;
        int bonusPoints = Math.min(continuousDays * 2, 15);
        int totalPoints = basePoints + bonusPoints;
        pointsService.changePoints(userId, totalPoints, 1,
                String.format("每日签到 基础+%d 连续%d天奖励+%d", basePoints, continuousDays, bonusPoints),
                today.format(DateTimeFormatter.ISO_DATE));

        Map<String, Object> result = new HashMap<>();
        result.put("points", totalPoints);
        result.put("continuousDays", continuousDays);
        return result;
    }

    @Override
    public boolean isCheckedInToday(Long userId) {
        LocalDate today = LocalDate.now();
        String key = Constants.CHECK_IN_BITMAP + userId + ":" + today.getYear();
        long offset = today.getDayOfYear() - 1;
        return Boolean.TRUE.equals(redisUtils.getBit(key, offset));
    }

    @Override
    public int getContinuousCheckInDays(Long userId) {
        User user = userMapper.selectById(userId);
        return user != null ? user.getContinuousCheckInDays() : 0;
    }

    @Override
    public Map<String, Object> getCheckInCalendar(Long userId, int year, int month) {
        String key = Constants.CHECK_IN_BITMAP + userId + ":" + year;
        YearMonth ym = YearMonth.of(year, month);
        int daysInMonth = ym.lengthOfMonth();

        List<Map<String, Object>> calendar = new ArrayList<>();
        for (int day = 1; day <= daysInMonth; day++) {
            LocalDate date = ym.atDay(day);
            long offset = date.getDayOfYear() - 1;
            boolean checked = Boolean.TRUE.equals(redisUtils.getBit(key, offset));

            Map<String, Object> dayInfo = new HashMap<>();
            dayInfo.put("day", day);
            dayInfo.put("checked", checked);
            calendar.add(dayInfo);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("year", year);
        result.put("month", month);
        result.put("calendar", calendar);
        result.put("totalCheckInDays", redisUtils.bitCount(key));
        return result;
    }

    @Override
    public List<Map<String, Object>> getLearningRanking(String type) {
        String key;
        LocalDateTime since;
        switch (type) {
            case "weekly":
                key = Constants.LEARNING_RANKING_WEEKLY;
                since = LocalDate.now().minusWeeks(1).atStartOfDay();
                break;
            case "monthly":
                key = Constants.LEARNING_RANKING_MONTHLY;
                since = LocalDate.now().minusMonths(1).atStartOfDay();
                break;
            default: // daily
                String todayKey = Constants.LEARNING_RANKING + ":" + LocalDate.now().format(DateTimeFormatter.ISO_DATE);
                var top = redisUtils.zReverseRangeWithScores(todayKey, 0, 49);
                if (top != null && !top.isEmpty()) {
                    // 收集userId批量查用户信息
                    List<Long> userIds = top.stream()
                            .map(t -> Long.parseLong(String.valueOf(t.getValue())))
                            .collect(Collectors.toList());
                    Map<Long, User> userMap = userMapper.selectBatchIds(userIds).stream()
                            .collect(Collectors.toMap(User::getId, u -> u));

                    return top.stream().map(t -> {
                        Map<String, Object> m = new HashMap<>();
                        Long uid = Long.parseLong(String.valueOf(t.getValue()));
                        m.put("userId", t.getValue());
                        m.put("studyTime", t.getScore().intValue());
                        User u = userMap.get(uid);
                        if (u != null) {
                            m.put("nickname", u.getNickname());
                            m.put("avatar", u.getAvatar());
                        }
                        return m;
                    }).collect(Collectors.toList());
                }
                return Collections.emptyList();
        }
        // 从数据库获取周/月排行
        return recordMapper.studyRanking(since, 50);
    }

    @Override
    public Map<String, Object> getUserRanking(Long userId) {
        String todayKey = Constants.LEARNING_RANKING + ":" + LocalDate.now().format(DateTimeFormatter.ISO_DATE);
        Long rank = redisUtils.zRank(todayKey, userId.toString());
        Double score = redisUtils.zScore(todayKey, userId.toString());

        Map<String, Object> result = new HashMap<>();
        result.put("rank", rank != null ? rank + 1 : 0);
        result.put("studyTime", score != null ? score.intValue() : 0);
        result.put("continuousCheckInDays", getContinuousCheckInDays(userId));
        result.put("totalStudyTime", recordMapper.totalStudyTime(userId));
        return result;
    }

    @Override
    public List<Map<String, Object>> getDailyStudyStats(Long userId, int days) {
        LocalDateTime since = LocalDate.now().minusDays(days).atStartOfDay();
        return recordMapper.dailyStudyStats(userId, since);
    }

    @Override
    public List<Map<String, Object>> getLearningHistory(Long userId, int page, int size) {
        int offset = (page - 1) * size;
        return recordMapper.selectHistory(userId, offset, size);
    }

    private int calcContinuousDays(Long userId, LocalDate today) {
        String key = Constants.CHECK_IN_BITMAP + userId + ":" + today.getYear();
        int count = 0;
        for (int i = today.getDayOfYear() - 1; i >= 0; i--) {
            if (Boolean.TRUE.equals(redisUtils.getBit(key, i))) {
                count++;
            } else {
                break;
            }
        }
        return count;
    }
}
