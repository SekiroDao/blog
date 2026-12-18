package com.tyb.blog.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tyb.blog.mapper.CommentMapper;
import com.tyb.blog.pojo.entity.Comment;
import com.tyb.blog.service.CommentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class CommentServiceImpl extends ServiceImpl<CommentMapper, Comment>implements CommentService {
    @Autowired
    private CommentMapper commentMapper;
}
