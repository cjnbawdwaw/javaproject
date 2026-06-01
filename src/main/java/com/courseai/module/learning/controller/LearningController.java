package com.courseai.module.learning.controller;

import com.courseai.common.response.Result;
import com.courseai.module.learning.dto.SaveProgressDTO;
import com.courseai.module.learning.service.LearningService;
import com.courseai.security.utils.SecurityContextUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/learning")
@RequiredArgsConstructor
public class LearningController {

    private final LearningService learningService;

    @PostMapping("/progress/save")
    public Result<Void> saveProgress(@Valid @RequestBody SaveProgressDTO dto) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        learningService.saveProgress(userId, dto);
        return Result.success();
    }

    @GetMapping("/progress/{courseId}")
    public Result<Map<String, Object>> getProgress(@PathVariable Long courseId) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(learningService.getProgress(userId, courseId));
    }

    @GetMapping("/progress/{courseId}/{chapterId}")
    public Result<Map<String, Object>> getChapterProgress(@PathVariable Long courseId, @PathVariable Long chapterId) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(learningService.getChapterProgress(userId, courseId, chapterId));
    }

    @PostMapping("/checkin")
    public Result<Map<String, Object>> checkIn() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(learningService.checkIn(userId));
    }

    @GetMapping("/checkin/today")
    public Result<Boolean> checkInToday() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(learningService.isCheckedInToday(userId));
    }

    @GetMapping("/checkin/days")
    public Result<Integer> checkInDays() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(learningService.getContinuousCheckInDays(userId));
    }

    @GetMapping("/checkin/calendar")
    public Result<Map<String, Object>> checkInCalendar(@RequestParam(defaultValue = "0") int year,
                                                        @RequestParam(defaultValue = "0") int month) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        if (year == 0) year = java.time.LocalDate.now().getYear();
        if (month == 0) month = java.time.LocalDate.now().getMonthValue();
        return Result.success(learningService.getCheckInCalendar(userId, year, month));
    }

    @GetMapping("/ranking")
    public Result<List<Map<String, Object>>> ranking(@RequestParam(defaultValue = "daily") String type) {
        return Result.success(learningService.getLearningRanking(type));
    }

    @GetMapping("/ranking/my")
    public Result<Map<String, Object>> myRanking() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(learningService.getUserRanking(userId));
    }

    @GetMapping("/stats/daily")
    public Result<List<Map<String, Object>>> dailyStats(@RequestParam(defaultValue = "7") int days) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(learningService.getDailyStudyStats(userId, days));
    }

    @GetMapping("/history")
    public Result<List<Map<String, Object>>> history(@RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "20") int size) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(learningService.getLearningHistory(userId, page, size));
    }
}
