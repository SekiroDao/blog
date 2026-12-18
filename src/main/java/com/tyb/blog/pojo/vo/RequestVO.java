package com.tyb.blog.pojo.vo;

import com.tyb.blog.pojo.entity.UserApply;
import lombok.Data;

import java.util.List;

@Data
public class RequestVO {
    private Long count;
    private List<UserApply> list;
}
