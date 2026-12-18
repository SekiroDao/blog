package com.tyb.blog.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
@TableName("sys_user")
@Data
@NoArgsConstructor
@AllArgsConstructor

public class User {
    private Long id;
    private String username;
    private String password;
    private Integer attention;
    private Integer fans;
    private String avatar;
    private LocalDateTime createTime;
    private String nickname;
    private String email;
    private String profile;
    private String position;
    private String location;
    private String website;
    private String github;
    private String phone;
}
