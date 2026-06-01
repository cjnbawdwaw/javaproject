package com.courseai.module.user.dto;

import lombok.Data;

@Data
public class UpdateUserDTO {

    private String nickname;
    private String email;
    private String phone;
    private String intro;
    private Integer gender;
}
