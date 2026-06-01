package com.courseai.module.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.courseai.common.exception.BusinessException;
import com.courseai.common.response.PageResult;
import com.courseai.common.response.ResultCode;
import com.courseai.module.admin.service.AdminService;
import com.courseai.module.course.entity.Course;
import com.courseai.module.course.entity.CoursePurchase;
import com.courseai.module.course.service.CourseService;
import com.courseai.module.course.mapper.CourseMapper;
import com.courseai.module.course.mapper.CoursePurchaseMapper;
import com.courseai.module.learning.mapper.LearningProgressMapper;
import com.courseai.module.learning.mapper.LearningRecordMapper;
import com.courseai.module.ai.mapper.QaConversationMapper;
import com.courseai.module.ai.mapper.QaMessageMapper;
import com.courseai.module.user.entity.User;
import com.courseai.module.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private final CourseMapper courseMapper;
    private final UserMapper userMapper;
    private final CoursePurchaseMapper purchaseMapper;
    private final LearningRecordMapper recordMapper;
    private final LearningProgressMapper progressMapper;
    private final QaConversationMapper qaConversationMapper;
    private final QaMessageMapper qaMessageMapper;
    private final CourseService courseService;

    // ========== 课程管理 ==========

    @Override
    public PageResult<Course> getCourses(int page, int size, String keyword, Integer status) {
        LambdaQueryWrapper<Course> wrapper = new LambdaQueryWrapper<Course>()
                .orderByDesc(Course::getSort)
                .orderByDesc(Course::getCreateTime);
        if (keyword != null && !keyword.isEmpty()) {
            wrapper.like(Course::getTitle, keyword);
        }
        if (status != null) {
            wrapper.eq(Course::getStatus, status);
        }
        Page<Course> result = courseMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    @Override
    public Course createCourse(Course course) {
        courseMapper.insert(course);
        courseService.syncCourseToEs(course);
        return course;
    }

    @Override
    public Course updateCourse(Course course) {
        courseMapper.updateById(course);
        courseService.syncCourseToEs(course);
        return course;
    }

    @Override
    public void deleteCourse(Long id) {
        courseMapper.deleteById(id);
        courseService.deleteCourseFromEs(id);
    }

    @Override
    public void updateCourseStatus(Long id, Integer status) {
        Course course = courseMapper.selectById(id);
        if (course == null) throw new BusinessException(ResultCode.COURSE_NOT_FOUND);
        course.setStatus(status);
        courseMapper.updateById(course);
        courseService.syncCourseToEs(course);
    }

    // ========== 用户管理 ==========

    @Override
    public PageResult<User> getUsers(int page, int size, String keyword) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                .orderByDesc(User::getCreateTime);
        if (keyword != null && !keyword.isEmpty()) {
            wrapper.and(w -> w.like(User::getUsername, keyword)
                    .or().like(User::getNickname, keyword)
                    .or().like(User::getEmail, keyword));
        }
        Page<User> result = userMapper.selectPage(new Page<>(page, size), wrapper);
        // 脱敏
        result.getRecords().forEach(u -> u.setPassword(null));
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    @Override
    public User updateUser(User user) {
        user.setPassword(null); // 不允许通过此接口修改密码
        userMapper.updateById(user);
        return user;
    }

    @Override
    public void updateUserStatus(Long id, Integer status) {
        User user = userMapper.selectById(id);
        if (user == null) throw new BusinessException(ResultCode.USER_NOT_FOUND);
        user.setStatus(status);
        userMapper.updateById(user);
    }

    // ========== 数据统计 ==========

    @Override
    public Map<String, Object> getDashboardStats() {
        Map<String, Object> stats = new HashMap<>();

        // 总用户数
        stats.put("totalUsers", userMapper.selectCount(null));
        // 总课程数
        stats.put("totalCourses", courseMapper.selectCount(
                new LambdaQueryWrapper<Course>().eq(Course::getStatus, 1)));
        // 今日活跃用户
        stats.put("todayActiveUsers", recordMapper.selectCount(
                new LambdaQueryWrapper<com.courseai.module.learning.entity.LearningRecord>()
                        .gt(com.courseai.module.learning.entity.LearningRecord::getCreateTime,
                                LocalDate.now().atStartOfDay())));
        // 总学习时长
        stats.put("totalStudyTime", recordMapper.totalStudyTime(null));

        return stats;
    }

    @Override
    public Map<String, Object> getCourseStats() {
        Map<String, Object> stats = new HashMap<>();
        Long total = courseMapper.selectCount(null);
        Long online = courseMapper.selectCount(
                new LambdaQueryWrapper<Course>().eq(Course::getStatus, 1));
        Long draft = courseMapper.selectCount(
                new LambdaQueryWrapper<Course>().eq(Course::getStatus, 0));
        stats.put("total", total);
        stats.put("online", online);
        stats.put("draft", draft);
        return stats;
    }

    @Override
    public Map<String, Object> getUserStats() {
        Map<String, Object> stats = new HashMap<>();
        Long total = userMapper.selectCount(null);
        // 今日新增
        Long today = userMapper.selectCount(
                new LambdaQueryWrapper<User>()
                        .gt(User::getCreateTime, LocalDate.now().atStartOfDay()));
        // 本周新增
        Long week = userMapper.selectCount(
                new LambdaQueryWrapper<User>()
                        .gt(User::getCreateTime, LocalDate.now().minusWeeks(1).atStartOfDay()));

        stats.put("total", total);
        stats.put("todayNew", today);
        stats.put("weekNew", week);
        return stats;
    }

    @Override
    public Map<String, Object> getQaStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalConversations", qaConversationMapper.selectCount(null));
        stats.put("totalMessages", qaMessageMapper.selectCount(null));
        return stats;
    }

    @Override
    public Map<String, Object> getRevenueStats() {
        Map<String, Object> stats = new HashMap<>();
        List<CoursePurchase> purchases = purchaseMapper.selectList(null);
        BigDecimal total = purchases.stream()
                .filter(p -> p.getPayStatus() == 1)
                .map(CoursePurchase::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        stats.put("totalRevenue", total);
        stats.put("totalOrders", purchases.size());
        return stats;
    }

    @Override
    public Map<String, Object> getDailyStats(String startDate, String endDate) {
        Map<String, Object> stats = new HashMap<>();
        LocalDate start = LocalDate.parse(startDate);
        LocalDate end = LocalDate.parse(endDate);

        // 每日新增用户
        List<Map<String, Object>> dailyUsers = userMapper.selectList(
                new LambdaQueryWrapper<User>()
                        .between(User::getCreateTime, start.atStartOfDay(), end.atTime(23, 59, 59))
        ).stream().collect(java.util.stream.Collectors.groupingBy(
                u -> u.getCreateTime().toLocalDate().toString(),
                java.util.stream.Collectors.counting()
        )).entrySet().stream().map(e -> {
            Map<String, Object> m = new HashMap<>();
            m.put("date", e.getKey());
            m.put("count", e.getValue());
            return m;
        }).collect(java.util.stream.Collectors.toList());

        stats.put("dailyNewUsers", dailyUsers);
        return stats;
    }
}
