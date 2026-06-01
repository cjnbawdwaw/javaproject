package com.courseai.module.course.controller;

import com.courseai.common.response.PageResult;
import com.courseai.common.response.Result;
import com.courseai.module.course.dto.CourseQueryDTO;
import com.courseai.module.course.entity.Category;
import com.courseai.module.course.service.CourseService;
import com.courseai.module.course.vo.CourseDetailVO;
import com.courseai.module.course.vo.CourseVO;
import com.courseai.security.utils.SecurityContextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/course")
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;

    @GetMapping("/list")
    public Result<PageResult<CourseVO>> list(CourseQueryDTO dto) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(courseService.queryCourses(dto, userId));
    }

    @GetMapping("/detail/{id}")
    public Result<CourseDetailVO> detail(@PathVariable Long id) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(courseService.getCourseDetail(id, userId));
    }

    @GetMapping("/categories")
    public Result<List<Category>> categories() {
        return Result.success(courseService.getCategories());
    }

    @GetMapping("/categories/tree")
    public Result<List<Category>> categoryTree() {
        return Result.success(courseService.getCategoryTree());
    }

    @GetMapping("/search")
    public Result<PageResult<CourseVO>> search(@RequestParam String keyword,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(courseService.searchCourses(keyword, page, size, userId));
    }

    @GetMapping("/my")
    public Result<List<CourseVO>> myCourses() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(courseService.getMyCourses(userId));
    }

    @PostMapping("/purchase/{id}")
    public Result<Void> purchase(@PathVariable Long id) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        courseService.purchaseCourse(userId, id);
        return Result.success("购买成功", null);
    }

    @GetMapping("/check-purchased/{id}")
    public Result<Boolean> checkPurchased(@PathVariable Long id) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(courseService.isPurchased(userId, id));
    }
}
