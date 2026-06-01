package com.courseai.module.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.courseai.module.ai.entity.KnowledgeDocument;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface KnowledgeDocumentMapper extends BaseMapper<KnowledgeDocument> {

    @Select("SELECT * FROM t_knowledge_document WHERE course_id = #{courseId} AND deleted = 0 AND status = 1 ORDER BY create_time DESC")
    List<KnowledgeDocument> selectByCourseId(Long courseId);
}
