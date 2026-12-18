package com.tyb.blog.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 短信验证码配置类
 */
@Data
@Component
@ConfigurationProperties(prefix = "sms.code")
public class SmsCodeProperties {
    /**
     * 验证码长度
     */
    private Integer length = 6;
    /**
     * 有效期（秒）
     */
    private Integer expire = 300;
    /**
     * 发送间隔（秒）
     */
    private Integer sendInterval = 60;
}