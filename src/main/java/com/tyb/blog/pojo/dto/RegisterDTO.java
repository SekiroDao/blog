package com.tyb.blog.pojo.dto;

import lombok.Data;

@Data
public class RegisterDTO {
    private String code;
    private String username;
    private String phone;
    private String password;
    private String confirmPassword;
}
