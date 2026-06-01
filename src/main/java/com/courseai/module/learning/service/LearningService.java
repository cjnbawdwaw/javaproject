package com.courseai.module.learning.service;

import com.courseai.module.learning.dto.SaveProgressDTO;

import java.util.List;
import java.util.Map;

public interface LearningService {

    void saveProgress(Long userId, SaveProgressDTO dto);

    Map<String, Object> getProgress(Long userId, Long courseId);

    Map<String, Object> getChapterProgress(Long userId, Long courseId, Long chapterId);

    Map<String, Object> checkIn(Long userId);

    boolean isCheckedInToday(Long userId);

    int getContinuousCheckInDays(Long userId);

    Map<String, Object> getCheckInCalendar(Long userId, int year, int month);

    List<Map<String, Object>> getLearningRanking(String type);

    Map<String, Object> getUserRanking(Long userId);

    List<Map<String, Object>> getDailyStudyStats(Long userId, int days);

    List<Map<String, Object>> getLearningHistory(Long userId, int page, int size);
}
