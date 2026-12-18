package com.tyb.blog.pojo.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FriendVO {
    private Long friendId;
    private String nickname;
    private String avatar;
    private String lastMessage;
    private LocalDateTime lastMessageTime;
}
