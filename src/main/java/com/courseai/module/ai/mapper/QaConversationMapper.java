package com.courseai.module.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.courseai.module.ai.entity.QaConversation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface QaConversationMapper extends BaseMapper<QaConversation> {

    @Select("SELECT * FROM t_qa_conversation WHERE user_id = #{userId} AND deleted = 0 ORDER BY create_time DESC")
    List<QaConversation> selectByUser(Long userId);

    @Select("SELECT * FROM t_qa_conversation WHERE user_id = #{userId} AND course_id = #{courseId} AND deleted = 0 ORDER BY create_time DESC")
    List<QaConversation> selectByUserAndCourse(Long userId, Long courseId);
}
