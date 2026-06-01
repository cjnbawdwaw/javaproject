package com.courseai.module.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.courseai.module.ai.entity.QaMessage;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface QaMessageMapper extends BaseMapper<QaMessage> {

    @Select("SELECT * FROM t_qa_message WHERE conversation_id = #{conversationId} AND deleted = 0 ORDER BY create_time ASC")
    List<QaMessage> selectByConversationId(Long conversationId);

    @Delete("UPDATE t_qa_message SET deleted = 1 WHERE conversation_id = #{conversationId}")
    int deleteByConversationId(Long conversationId);
}
