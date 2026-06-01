package com.courseai.module.user.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_user")
public class User extends BaseEntity {

    private String username;
    private String password;
    private String nickname;
    private String avatar;
    private String email;
    private String phone;
    private String role;          // ROLE_USER, ROLE_ADMIN, ROLE_TEACHER
    private Integer status;       // 0-正常 1-禁用
    private String intro;         // 个人简介
    private Integer gender;       // 0-未知 1-男 2-女
    private Integer loginCount;   // 登录次数
    private java.time.LocalDateTime lastLoginTime;
    private Integer totalStudyTime; // 总学习时长(秒)
    private Integer continuousCheckInDays; // 连续签到天数
    private Integer points;       // 积分余额
}
