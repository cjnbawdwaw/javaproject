package com.courseai.module.admin.service;

import com.courseai.common.response.PageResult;
import com.courseai.module.course.entity.Course;
import com.courseai.module.user.entity.User;

import java.util.Map;

public interface AdminService {

    // 课程管理
    PageResult<Course> getCourses(int page, int size, String keyword, Integer status);
    Course createCourse(Course course);
    Course updateCourse(Course course);
    void deleteCourse(Long id);
    void updateCourseStatus(Long id, Integer status);

    // 用户管理
    PageResult<User> getUsers(int page, int size, String keyword);
    User updateUser(User user);
    void updateUserStatus(Long id, Integer status);

    // 数据统计
    Map<String, Object> getDashboardStats();
    Map<String, Object> getCourseStats();
    Map<String, Object> getUserStats();
    Map<String, Object> getQaStats();
    Map<String, Object> getRevenueStats();
    Map<String, Object> getDailyStats(String startDate, String endDate);
}
