package com.courseai.module.user.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private String email;
    private String phone;
    private String role;
    private Integer status;
    private String intro;
    private Integer gender;
    private Integer loginCount;
    private LocalDateTime lastLoginTime;
    private Integer totalStudyTime;
    private Integer continuousCheckInDays;
    private Integer points;
    private LocalDateTime createTime;
}
