package com.courseai.module.course.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_course")
public class Course extends BaseEntity {

    private String title;
    private String description;
    private String cover;
    private Long categoryId;
    private Long teacherId;
    private BigDecimal price;
    private BigDecimal originalPrice;
    private Integer status;          // 0-草稿 1-已发布 2-已下架
    private Integer difficulty;      // 1-初级 2-中级 3-高级
    private Integer totalDuration;   // 总时长(秒)
    private Integer totalChapters;
    private Integer totalStudents;   // 学习人数
    private Double rating;           // 评分
    private Integer ratingCount;     // 评价数量
    private Integer sort;            // 排序
    private String tags;             // 标签, 逗号分隔
    private String objectives;       // 学习目标
    private String prerequisites;    // 先修要求
}
