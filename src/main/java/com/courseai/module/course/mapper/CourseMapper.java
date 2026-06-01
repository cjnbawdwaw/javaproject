package com.courseai.module.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.courseai.module.course.entity.Course;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface CourseMapper extends BaseMapper<Course> {

    @Update("UPDATE t_course SET total_students = total_students + 1 WHERE id = #{courseId}")
    int incrementStudents(@Param("courseId") Long courseId);

    @Select("SELECT * FROM t_course WHERE id IN (SELECT course_id FROM t_course_purchase WHERE user_id = #{userId} AND pay_status = 1 AND deleted = 0)")
    List<Course> selectUserCourses(@Param("userId") Long userId);
}
