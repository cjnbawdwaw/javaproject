package com.courseai.module.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.courseai.module.course.entity.CoursePurchase;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.Set;

@Mapper
public interface CoursePurchaseMapper extends BaseMapper<CoursePurchase> {

    @Select("SELECT COUNT(*) FROM t_course_purchase WHERE user_id = #{userId} AND course_id = #{courseId} AND pay_status = 1 AND deleted = 0")
    int countByUserAndCourse(Long userId, Long courseId);

    @Select("SELECT course_id FROM t_course_purchase WHERE user_id = #{userId} AND pay_status = 1 AND deleted = 0")
    Set<Long> selectPurchasedCourseIds(Long userId);
}
