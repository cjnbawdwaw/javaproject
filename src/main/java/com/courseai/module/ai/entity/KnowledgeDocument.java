package com.courseai.module.ai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_knowledge_document")
public class KnowledgeDocument extends BaseEntity {

    private Long courseId;
    private String fileName;
    private String fileUrl;
    private String fileType;       // pdf, docx, pptx, image
    private Long fileSize;
    private String content;        // 解析后的文本内容
    private String vectorId;       // Milvus中的向量ID列表(逗号分隔)
    private Integer chunkCount;    // 分块数量
    private Integer status;        // 0-处理中 1-已完成 2-失败
}
