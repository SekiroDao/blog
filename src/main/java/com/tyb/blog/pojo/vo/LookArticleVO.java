package com.tyb.blog.pojo.vo;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.awt.*;
import java.time.LocalDateTime;
@Data
public class LookArticleVO {
    private Long id;
    private String title;
    private Integer likeCount;
    private LocalDateTime createTime;
    private String image;
    private Integer viewCount;
    private Long commentCount;
    private String avatar;
    // 当前登录用户是否点过赞；不随 Redis 缓存走，每次按 like:article:{id} 集合现查
    private Boolean isLiked;
}
