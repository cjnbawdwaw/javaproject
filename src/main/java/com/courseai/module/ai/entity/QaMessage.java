package com.courseai.module.ai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_qa_message")
public class QaMessage extends BaseEntity {

    private Long conversationId;
    private Long userId;
    private String role;          // user / assistant
    private String content;
    private String sources;       // 引用来源(JSON)
    private Integer tokens;       // token消耗
}
