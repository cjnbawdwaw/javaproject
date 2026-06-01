package com.courseai.module.points.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_points_redemption")
public class PointsRedemption extends BaseEntity {
    private Long userId;
    private Long productId;
    private String productName;
    private String productImage;
    private Integer pointsCost;
}
