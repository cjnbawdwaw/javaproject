package com.courseai.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.courseai.module.learning.entity.LearningProgress;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface LearningProgressMapper extends BaseMapper<LearningProgress> {

    @Select("SELECT * FROM t_learning_progress WHERE user_id = #{userId} AND course_id = #{courseId} AND chapter_id = #{chapterId} AND deleted = 0 LIMIT 1")
    LearningProgress selectByUserCourseChapter(Long userId, Long courseId, Long chapterId);

    @Select("SELECT COUNT(*) FROM t_learning_progress WHERE user_id = #{userId} AND course_id = #{courseId} AND status = 2 AND deleted = 0")
    int countCompletedChapters(Long userId, Long courseId);

    @Select("SELECT COUNT(*) FROM t_learning_progress WHERE user_id = #{userId} AND course_id = #{courseId} AND deleted = 0")
    int countTotalChapters(Long userId, Long courseId);
}
