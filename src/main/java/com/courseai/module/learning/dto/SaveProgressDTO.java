package com.courseai.module.learning.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SaveProgressDTO {

    @NotNull(message = "课程ID不能为空")
    private Long courseId;

    @NotNull(message = "章节ID不能为空")
    private Long chapterId;

    @NotNull(message = "播放位置不能为空")
    private Integer currentTime;

    private Integer duration;    // 视频总时长(秒)
    private Integer studyTime;   // 本次学习时长(秒)
}
