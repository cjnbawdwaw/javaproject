package com.courseai.module.course.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_course_purchase")
public class CoursePurchase extends BaseEntity {

    private Long userId;
    private Long courseId;
    private BigDecimal amount;
    private String orderNo;
    private Integer payStatus;    // 0-待支付 1-已支付 2-已退款
    private LocalDateTime payTime;
}
