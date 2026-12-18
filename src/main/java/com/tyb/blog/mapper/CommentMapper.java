package com.tyb.blog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tyb.blog.pojo.entity.Comment;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CommentMapper extends BaseMapper<Comment> {
}
