package com.courseai.module.course.dto;

import lombok.Data;

@Data
public class CourseQueryDTO {

    private Long categoryId;
    private Integer difficulty;
    private String keyword;
    private String orderBy = "sort";
    private String orderDir = "DESC";
    private Integer page = 1;
    private Integer size = 20;
}
