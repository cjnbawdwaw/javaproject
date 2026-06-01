package com.courseai.module.course.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CourseVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String title;
    private String description;
    private String cover;
    private Long categoryId;
    private String categoryName;
    private Long teacherId;
    private String teacherName;
    private BigDecimal price;
    private BigDecimal originalPrice;
    private Integer status;
    private Integer difficulty;
    private Integer totalDuration;
    private Integer totalChapters;
    private Integer totalStudents;
    private Double rating;
    private Integer ratingCount;
    private String tags;
    private String objectives;
    private Boolean purchased;
    private LocalDateTime createTime;
}
