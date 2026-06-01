package com.courseai.module.course.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_category")
public class Category extends BaseEntity {

    private String name;
    private Long parentId;
    private Integer sort;
    private String icon;
    private Integer status; // 0-隐藏 1-显示

    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private java.util.List<Category> subCategories;
}
