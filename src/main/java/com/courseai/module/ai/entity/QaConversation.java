package com.courseai.module.ai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_qa_conversation")
public class QaConversation extends BaseEntity {

    private Long userId;
    private Long courseId;
    private String title;
    private Integer messageCount;
}
