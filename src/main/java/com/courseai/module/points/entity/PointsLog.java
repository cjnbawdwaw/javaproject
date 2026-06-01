package com.courseai.module.points.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_points_log")
public class PointsLog extends BaseEntity {
    private Long userId;
    private Integer points;
    private Integer balance;
    private Integer type;
    private String remark;
    private String bizId;
}
