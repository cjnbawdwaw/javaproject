package com.courseai.module.course.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseDocument {

    private String id;
    private Long courseId;
    private String title;
    private String description;
    private String categoryName;
    private String teacherName;
    private BigDecimal price;
    private Integer difficulty;
    private Double rating;
    private Integer totalStudents;
    private String tags;
}
