package com.tyb.blog.pojo.entity;

import lombok.Data;

import java.time.LocalDateTime;
@Data
public class UserFriend {
    private Long id;
    private Long userId;
    private Long friendId;
    private String friendNickname;
    private String friendAvatar;
    private LocalDateTime createTime;
}
