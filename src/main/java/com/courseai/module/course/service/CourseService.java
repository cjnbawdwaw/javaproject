package com.courseai.module.course.service;

import com.courseai.common.response.PageResult;
import com.courseai.module.course.dto.CourseQueryDTO;
import com.courseai.module.course.entity.Course;
import com.courseai.module.course.vo.CourseDetailVO;
import com.courseai.module.course.vo.CourseVO;
import com.courseai.module.course.entity.Category;

import java.util.List;

public interface CourseService {

    PageResult<CourseVO> queryCourses(CourseQueryDTO dto, Long userId);

    CourseDetailVO getCourseDetail(Long courseId, Long userId);

    List<Category> getCategories();

    List<Category> getCategoryTree();

    PageResult<CourseVO> searchCourses(String keyword, int page, int size, Long userId);

    List<CourseVO> getMyCourses(Long userId);

    void purchaseCourse(Long userId, Long courseId);

    boolean isPurchased(Long userId, Long courseId);

    void syncCourseToEs(Course course);

    void deleteCourseFromEs(Long courseId);

    int syncAllCoursesToEs();
}
