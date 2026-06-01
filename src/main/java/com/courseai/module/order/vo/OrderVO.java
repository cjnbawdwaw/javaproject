package com.courseai.module.order.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class OrderVO {
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String orderType;       // course / points
    private String orderNo;
    private String itemName;
    private BigDecimal amount;
    private Integer pointsCost;
    private Integer payStatus;      // 0=待支付 1=已支付
    private LocalDateTime orderTime;
}
