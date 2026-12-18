package com.tyb.blog.service.impl;

import com.tyb.blog.service.SignService;
import com.tyb.blog.tools.BaseContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class SignServiceImpl implements SignService {

    @Autowired
    private StringRedisTemplate redisTemplate;

    private static final String SIGN_SCRIPT =
            "local key = KEYS[1]\n" +
            "local today = tonumber(ARGV[1])\n" +
            "local signed = redis.call('getbit', key, today)\n" +
            "if signed == 1 then return 0 end\n" +
            "redis.call('setbit', key, today, 1)\n" +
            "local cnt = 1\n" +
            "local d = today -1\n" +
            "while d >= 0 do\n" +
            "  if redis.call('getbit', key, d) == 1 then cnt = cnt+1; d = d-1\n" +
            "  else break end\n" +
            "end\n" +
            "return cnt";

    // 只读版：不写位图。今天还没签就从昨天往前数，否则一查就等于替用户签了
    private static final String CONTINUOUS_SCRIPT =
            "local key = KEYS[1]\n" +
            "local today = tonumber(ARGV[1])\n" +
            "local d = today\n" +
            "if redis.call('getbit', key, d) == 0 then d = d - 1 end\n" +
            "local cnt = 0\n" +
            "while d >= 0 do\n" +
            "  if redis.call('getbit', key, d) == 1 then cnt = cnt + 1; d = d - 1\n" +
            "  else break end\n" +
            "end\n" +
            "return cnt";

    // 签到
    public Integer userSign(Long userId) {
        int dayOfYear = LocalDate.now().getDayOfYear();
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptText(SIGN_SCRIPT);
        script.setResultType(Long.class);

        Long res = redisTemplate.execute(script,
                Collections.singletonList("sign:" + userId),
                String.valueOf(dayOfYear));
        return res.intValue();
    }

    // 获取连续签到天数
    public Integer getContinuousSignDays(Long userId) {
        int dayOfYear = LocalDate.now().getDayOfYear();
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptText(CONTINUOUS_SCRIPT);
        script.setResultType(Long.class);

        Long res = redisTemplate.execute(script,
                Collections.singletonList("sign:" + userId),
                String.valueOf(dayOfYear));
        return res.intValue();
    }

    public List<Integer> getCurrentMonthSignData() {
        Long userId= BaseContext.getCurrentId();
        LocalDate now = LocalDate.now();
        int year = now.getYear();
        int month = now.getMonthValue();

        // 1. 获取这个月有多少天
        int lengthOfMonth = now.lengthOfMonth();

        // 2. 构造结果集合
        List<Integer> result = new ArrayList<>();

        // 3. 循环每一天，查Redis
        for (int day = 1; day <= lengthOfMonth; day++) {
            // 构建 年月日 → 一年中的第几天 (1~365)
            LocalDate date = LocalDate.of(year, month, day);
            int dayOfYear = date.getDayOfYear();

            // 去Redis查bit位：0=未签到 1=已签到
            Boolean bit = redisTemplate.opsForValue().getBit("sign:" + userId, dayOfYear);
            result.add(Boolean.TRUE.equals(bit) ? 1 : 0);
        }

        return result;
    }
}