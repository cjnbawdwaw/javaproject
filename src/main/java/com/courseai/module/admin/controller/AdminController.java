package com.courseai.module.admin.controller;

import com.courseai.common.response.PageResult;
import com.courseai.common.response.Result;
import com.courseai.module.admin.service.AdminService;
import com.courseai.module.course.entity.Course;
import com.courseai.module.course.service.CourseService;
import com.courseai.module.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;
    private final CourseService courseService;

    // ========== 课程管理 ==========

    @GetMapping("/courses")
    public Result<PageResult<Course>> getCourses(@RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int size,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) Integer status) {
        return Result.success(adminService.getCourses(page, size, keyword, status));
    }

    @PostMapping("/course")
    public Result<Course> createCourse(@RequestBody Course course) {
        return Result.success(adminService.createCourse(course));
    }

    @PutMapping("/course")
    public Result<Course> updateCourse(@RequestBody Course course) {
        return Result.success(adminService.updateCourse(course));
    }

    @DeleteMapping("/course/{id}")
    public Result<Void> deleteCourse(@PathVariable Long id) {
        adminService.deleteCourse(id);
        return Result.success();
    }

    @PutMapping("/course/{id}/status")
    public Result<Void> updateCourseStatus(@PathVariable Long id, @RequestParam Integer status) {
        adminService.updateCourseStatus(id, status);
        return Result.success();
    }

    // ========== 用户管理 ==========

    @GetMapping("/users")
    public Result<PageResult<User>> getUsers(@RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "20") int size,
                                              @RequestParam(required = false) String keyword) {
        return Result.success(adminService.getUsers(page, size, keyword));
    }

    @PutMapping("/user")
    public Result<User> updateUser(@RequestBody User user) {
        return Result.success(adminService.updateUser(user));
    }

    @PutMapping("/user/{id}/status")
    public Result<Void> updateUserStatus(@PathVariable Long id, @RequestParam Integer status) {
        adminService.updateUserStatus(id, status);
        return Result.success();
    }

    // ========== 数据统计 ==========

    @GetMapping("/stats/dashboard")
    public Result<Map<String, Object>> dashboardStats() {
        return Result.success(adminService.getDashboardStats());
    }

    @GetMapping("/stats/courses")
    public Result<Map<String, Object>> courseStats() {
        return Result.success(adminService.getCourseStats());
    }

    @GetMapping("/stats/users")
    public Result<Map<String, Object>> userStats() {
        return Result.success(adminService.getUserStats());
    }

    @GetMapping("/stats/qa")
    public Result<Map<String, Object>> qaStats() {
        return Result.success(adminService.getQaStats());
    }

    @GetMapping("/stats/revenue")
    public Result<Map<String, Object>> revenueStats() {
        return Result.success(adminService.getRevenueStats());
    }

    @GetMapping("/stats/daily")
    public Result<Map<String, Object>> dailyStats(@RequestParam String startDate,
                                                   @RequestParam String endDate) {
        return Result.success(adminService.getDailyStats(startDate, endDate));
    }

    // ========== ES 同步 ==========

    @PostMapping("/es/sync-all")
    public Result<Map<String, Object>> syncAllToEs() {
        int count = courseService.syncAllCoursesToEs();
        return Result.success(Map.of("synced", count));
    }
}
