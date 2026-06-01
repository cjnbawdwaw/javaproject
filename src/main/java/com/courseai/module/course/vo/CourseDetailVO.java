package com.courseai.module.course.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
public class CourseDetailVO extends CourseVO {

    private String prerequisites;
    private List<ChapterVO> chapters;
    private Double progress;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long lastChapterId;

    @Data
    public static class ChapterVO {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        private String title;
        private String description;
        private String videoUrl;
        private Integer duration;
        private Integer sort;
        private String resourceUrl;
        private Boolean completed;
    }
}
