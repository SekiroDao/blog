package com.tyb.blog.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tyb.blog.mapper.ArticleMapper;
import com.tyb.blog.mapper.UserMapper;
import com.tyb.blog.pojo.entity.User;
import com.tyb.blog.pojo.vo.StatsVO;
import com.tyb.blog.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.DayOfWeek;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/stats")
@Slf4j
public class StatsController {

    // 与 UserServiceImpl 登录时写入的是同一个 ZSET
    private static final String LOGIN_ZSET_KEY = "user:lastLogin";
    private static final long ACTIVE_WINDOW_MILLIS = 7L * 24 * 60 * 60 * 1000;

    @Autowired
    private ArticleMapper articleMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @GetMapping
    public Result<StatsVO> getStats() {
        long articleCount = articleMapper.selectCount(null);

        // 本周从周一 00:00 算起，周日回退到上一个周一
        LocalDateTime weekStart = LocalDateTime.now()
                .with(DayOfWeek.MONDAY)
                .toLocalDate()
                .atStartOfDay();
        long newUserThisWeek = userMapper.selectCount(
                new LambdaQueryWrapper<User>().ge(User::getCreateTime, weekStart)
        );

        // 近七天登录过的用户：ZSET 里 score 在窗口内的 member 数，同一用户多次登录只算一次
        long activeUserCount = stringRedisTemplate.opsForZSet().count(
                LOGIN_ZSET_KEY,
                System.currentTimeMillis() - ACTIVE_WINDOW_MILLIS,
                Long.MAX_VALUE
        );

        log.info("平台统计: 文章总数={}, 活跃用户={}, 本周新增={}", articleCount, activeUserCount, newUserThisWeek);
        return Result.success(new StatsVO(articleCount, activeUserCount, newUserThisWeek));
    }
}
