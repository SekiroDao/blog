package com.tyb.blog.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class StatsVO {
    private Long articleCount;      // 文章总数
    private Long activeUserCount;   // 当前在线用户数
    private Long newUserThisWeek;   // 本周新增注册用户数
}
