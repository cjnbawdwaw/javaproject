package com.courseai.module.course.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_coupon")
public class Coupon extends BaseEntity {
    private String name;
    private String description;
    private Integer type;          // 1-满减 2-折扣 3-免费
    private BigDecimal discountValue;
    private BigDecimal minAmount;
    private Integer totalCount;
    private Integer usedCount;
    private Integer perUserLimit;
    private Integer validDays;
    private Integer status;        // 0-禁用 1-启用
}
