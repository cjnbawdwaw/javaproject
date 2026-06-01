package com.courseai.module.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.courseai.module.course.entity.Chapter;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ChapterMapper extends BaseMapper<Chapter> {

    @Select("SELECT * FROM t_chapter WHERE course_id = #{courseId} AND deleted = 0 ORDER BY sort ASC")
    List<Chapter> selectByCourseId(Long courseId);
}
