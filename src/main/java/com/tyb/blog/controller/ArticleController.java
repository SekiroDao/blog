package com.tyb.blog.controller;

import com.tyb.blog.pojo.dto.ArticleDTO;
import com.tyb.blog.pojo.entity.Comment;
import com.tyb.blog.pojo.entity.Content;
import com.tyb.blog.pojo.vo.ArticleVO;
import com.tyb.blog.pojo.vo.CommentVO;
import com.tyb.blog.pojo.vo.LookArticleVO;
import com.tyb.blog.result.Result;
import com.tyb.blog.service.ArticleService;
import com.tyb.blog.tools.BaseContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/article")
@Slf4j
public class ArticleController {

    @Autowired
    private ArticleService articleService;

    /**
     * 点赞 / 取消点赞
     */
    @PostMapping("/like/{articleId}")
    public Result<Boolean> like(@PathVariable Long articleId) {
        Long userId= BaseContext.getCurrentId();
        boolean isLike = articleService.like(articleId, userId);
        return Result.success(isLike);
    }

    /**
     * 获取点赞数量
     */
    @GetMapping("/like/count/{articleId}")
    public Result<Long> getLikeCount(@PathVariable Long articleId) {
        Long count = articleService.getLikeCount(articleId);
        return Result.success(count);
    }
    @GetMapping
    public Result<List> getHotArticle(){
        List<LookArticleVO> hotArticle = articleService.getHotArticle();
        return Result.success(hotArticle);
    }

    @PostMapping("/create")
    public Result createArticle(@RequestBody ArticleDTO articleDTO){
        articleService.createArticle(articleDTO);
        return Result.success();
    }
    @GetMapping("/getArticle")
    public Result<ArticleVO> getArticle(Long id){
        return Result.success(articleService.getArticle(id));
    }

    @PostMapping("/comment")
    public Result commentArticle(@RequestBody Comment comment){
        articleService.insertComment(comment);
        return Result.success();
    }
    @GetMapping("/comment")
    public Result<List> getComment(Long articleId){
        List<CommentVO> list=articleService.getCommentList(articleId);
        return Result.success(list);
    }
    @GetMapping("/fresh")
    public Result<ArticleVO> getArticleByFresh(Long id){
        return Result.success(articleService.fresh(id));
    }
    @PostMapping(value="/summary",produces = "text/event-stream;charset=UTF-8")
    public SseEmitter getSummary(@RequestBody Content content) {

        return articleService.getSummary(content.getContent());
    }

    @GetMapping("/getHotContent")
    public Result<List> getHotContent(){
        return Result.success(articleService.getHotContent());
    }

}