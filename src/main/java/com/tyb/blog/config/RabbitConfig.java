package com.tyb.blog.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    // 1. 声明队列 → 项目启动自动调用创建
    @Bean
    public Queue asyncDbQueue() {
        // 参数：队列名称, 是否持久化(true=重启不丢), 排他(false), 自动删除(false)
        return new Queue("async.save.db.queue", true, false, false);
    }
    @Bean
    public MessageConverter messageConverter() {
        ObjectMapper objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule()); // 注册时间模块

        return new Jackson2JsonMessageConverter(objectMapper);
    }
    @Bean
    public Queue insertCommentQueue() {
        return new Queue("async.save.db.insertComment.queue", true); // 持久化队列
    }


}