package com.tyb.blog.pojo.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CommentVO {
    private Long commentId;
    private Long userId;
    private String username;
    private LocalDateTime createTime;
    private String content;
    private Long likeCount;
    private String avatar;
    private String nickname;
}
