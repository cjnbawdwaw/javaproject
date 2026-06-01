package com.courseai.module.points.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_points_product")
public class PointsProduct extends BaseEntity {
    private String name;
    private String description;
    private String image;
    private Integer points;
    private Integer stock;
    private Integer status;
    private Integer sort;
    private String propType;
    private String effectConfig;
}
