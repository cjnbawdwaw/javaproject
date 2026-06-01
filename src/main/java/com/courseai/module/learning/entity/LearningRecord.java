package com.courseai.module.learning.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_learning_record")
public class LearningRecord extends BaseEntity {

    private Long userId;
    private Long courseId;
    private Long chapterId;
    private Integer studyTime;      // 本次学习时长(秒)
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;         // 0-学习中 1-已完成
}
