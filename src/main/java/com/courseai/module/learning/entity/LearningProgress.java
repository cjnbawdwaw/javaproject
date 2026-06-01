package com.courseai.module.learning.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_learning_progress")
public class LearningProgress extends BaseEntity {

    private Long userId;
    private Long courseId;
    private Long chapterId;
    private Integer progress;        // 进度百分比 0-100
    private Integer currentTime;     // 当前播放位置(秒)
    private Integer status;          // 0-未开始 1-学习中 2-已完成
}
