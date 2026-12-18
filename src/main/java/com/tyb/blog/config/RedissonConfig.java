package com.tyb.blog.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RedissonConfig {

    @Bean
    public RedissonClient redissonClient() {
        Config config = new Config();
        // 单节点Redis配置（根据你的实际地址修改）
        config.useSingleServer()
              .setAddress("redis://192.168.100.128:6379")
              .setPassword(null); // 有密码就填密码
        
        return Redisson.create(config);
    }
}