package com.tyb.blog.pojo.dto;

import lombok.Data;

@Data
public class FriendRequestDTO {
    private Long targetUserId;
    private String nickname;
    private String applyRemark;
}
