package com.tyb.blog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tyb.blog.pojo.entity.Article;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;


@Mapper
public interface ArticleMapper extends BaseMapper<Article> {

    // 点赞 +1
    @Update("UPDATE t_article SET like_count = like_count + 1 WHERE id = #{id}")
    void incrementLikeCount(@Param("id") Long id);

    // 点赞 -1
    @Update("UPDATE t_article SET like_count = like_count - 1 WHERE id = #{id}")
    void decrementLikeCount(@Param("id") Long id);
}