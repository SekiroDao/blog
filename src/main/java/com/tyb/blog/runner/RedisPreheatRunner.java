package com.tyb.blog.runner;

import com.tyb.blog.service.ArticleService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;

/**
 * 项目启动后：自动把文章数据 + 浏览数 预热到 Redis
 */
@Component
public class RedisPreheatRunner implements CommandLineRunner {

    @Resource
    private ArticleService articleService;

    @Override
    public void run(String... args) throws Exception {
        System.out.println("=== 项目启动，开始预热 Redis ===");
        
        // 1. 预热所有文章基础数据
        articleService.preheatAllArticles();
        
        // 2. 预热所有文章浏览数


        System.out.println("=== Redis 预热完成 ===");
    }
}