package com.tyb.blog.pojo.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ArticleDTO {
    private String title;
    private String content;
    private String image;
    private String type;
}
