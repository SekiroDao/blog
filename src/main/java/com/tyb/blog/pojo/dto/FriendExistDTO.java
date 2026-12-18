package com.tyb.blog.pojo.dto;

import lombok.Data;

@Data
public class FriendExistDTO {
    private Long targetUserId;
    private String nickname;
}
