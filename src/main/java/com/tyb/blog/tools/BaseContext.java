package com.tyb.blog.tools;

public class BaseContext {
    // ThreadLocal 保证线程隔离，每个请求存自己的用户ID
    private static final ThreadLocal<Long> THREAD_LOCAL = new ThreadLocal<>();

    // 原始 token，供下游服务（Python agent）透传鉴权用
    private static final ThreadLocal<String> TOKEN_THREAD_LOCAL = new ThreadLocal<>();

    // 设置当前用户ID
    public static void setCurrentId(Long userId) {
        THREAD_LOCAL.set(userId);
    }

    // 获取当前用户ID
    public static Long getCurrentId() {
        return THREAD_LOCAL.get();
    }

    // 清除当前线程数据（防止内存泄漏）
    public static void removeCurrentId() {
        THREAD_LOCAL.remove();
    }

    public static void setToken(String token) {
        TOKEN_THREAD_LOCAL.set(token);
    }

    public static String getToken() {
        return TOKEN_THREAD_LOCAL.get();
    }

    public static void removeToken() {
        TOKEN_THREAD_LOCAL.remove();
    }
}