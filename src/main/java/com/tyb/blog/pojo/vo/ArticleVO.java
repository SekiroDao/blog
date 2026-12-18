package com.tyb.blog.pojo.vo;

import io.netty.util.collection.LongObjectHashMap;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class ArticleVO {
    private Long id;
    private String title;        // 标题
    private String content;      // 内容
    private Long likeCount=0L;   // 点赞数
    private LocalDateTime createTime;
    private String image;

    private String avatar;
    private String nickname;
    private Long articleNum;
    private List recommendedArticles;
    private String type;
    private Integer viewCount;
}
