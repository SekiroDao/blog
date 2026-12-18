package com.tyb.blog.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.tyb.blog.pojo.dto.ArticleDTO;
import com.tyb.blog.pojo.entity.Article;
import com.tyb.blog.pojo.entity.Comment;
import com.tyb.blog.pojo.vo.ArticleVO;
import com.tyb.blog.pojo.vo.CommentVO;
import com.tyb.blog.pojo.vo.LookArticleVO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

public interface ArticleService extends IService<Article> {
    boolean like(Long articleId, Long userId);
    Long getLikeCount(Long articleId);

    List<LookArticleVO> getHotArticle();

    void createArticle(ArticleDTO articleDTO);

    ArticleVO getArticle(Long id);
    List incrementViewCount(Long articleId);

    void preheatAllArticles();

    void insertComment(Comment comment);

    List<CommentVO> getCommentList(Long articleId);

    ArticleVO fresh(Long id);

    SseEmitter getSummary(String content);

    List<ArticleVO> getHotContent();
}
