package com.tyb.blog.websocket;

import cn.hutool.json.JSONUtil;
import com.tyb.blog.constant.JwtClaimsConstant;
import com.tyb.blog.mapper.FriendMapper;
import com.tyb.blog.pojo.vo.StatusVO;
import com.tyb.blog.properties.JwtProperties;
import com.tyb.blog.service.FriendService;
import com.tyb.blog.tools.JwtUtil;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.websocket.*;
import javax.websocket.server.PathParam;
import javax.websocket.server.ServerEndpoint;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ServerEndpoint("/ws/{token}")
@Slf4j
public class WebSocketServer implements ApplicationContextAware {

    // 在线用户池：userId -> Session
    private static final Map<Long, Session> SESSION_POOL = new ConcurrentHashMap<>();

    // 心跳时间：userId -> 最后心跳时间戳
    private static final Map<Long, Long> LAST_HEARTBEAT = new ConcurrentHashMap<>();

    private static ApplicationContext applicationContext;

    // 心跳超时 30 秒
    private static final long HEARTBEAT_TIMEOUT = 30 * 1000;

    // ✅ 关键修复：必须写 public 无参构造！！！


    // ==================== 连接建立 ====================
    @OnOpen
    public void onOpen(Session session, @PathParam("token") String token) {
        try {
            if (token == null || token.isEmpty()) {
                log.error("WebSocket token 为空");
                close(session);
                return;
            }

            JwtProperties jwtProperties = applicationContext.getBean(JwtProperties.class);
            Claims claims = JwtUtil.parseJWT(jwtProperties.getUserSecretKey(), token);
            Long userId = Long.parseLong(claims.get(JwtClaimsConstant.USER_ID).toString());

            // 存入在线池 + 心跳
            SESSION_POOL.put(userId, session);
            LAST_HEARTBEAT.put(userId, System.currentTimeMillis());
            log.info("用户{} 连接成功", userId);

            // ✅ 修复：从静态上下文获取 FriendService
            FriendService friendService = applicationContext.getBean(FriendService.class);
            friendService.sendStatusToFriend(userId);

        } catch (Exception e) {
            log.error("WebSocket 连接失败", e);
            close(session);
        }
    }

    // ==================== 接收消息（心跳）====================
    @OnMessage
    public void onMessage(String message, Session session, @PathParam("token") String token) {
        try {
            // 只在第一次解析 token 拿到 userId
            JwtProperties jwtProperties = applicationContext.getBean(JwtProperties.class);
            Claims claims = JwtUtil.parseJWT(jwtProperties.getUserSecretKey(), token);
            Long userId = Long.parseLong(claims.get(JwtClaimsConstant.USER_ID).toString());

            // 心跳处理
            if ("ping".equals(message)) {
                LAST_HEARTBEAT.put(userId, System.currentTimeMillis());
                sendText(session, "pong");
            }

        } catch (Exception e) {
            log.error("心跳处理异常", e);
        }
    }

    // ==================== 关闭连接 ====================
    @OnClose
    public void onClose(Session session) {
        try {
            // 遍历删除，不需要token！最安全！
            SESSION_POOL.entrySet().removeIf(entry -> {
                if (session.equals(entry.getValue())) {
                    Long userId = entry.getKey();
                    FriendMapper friendMapper = applicationContext.getBean(FriendMapper.class);
                    List<Long> friendIds = friendMapper.getFriendId(userId);
                    StatusVO statusVO = new StatusVO();
                    statusVO.setStatus(false);
                    for (Long friendId : friendIds) {
                        statusVO.setFriendId(userId);
                        sendToUser(friendId,statusVO);
                    }

                    LAST_HEARTBEAT.remove(entry.getKey());
                    log.info("用户{} 断开连接", entry.getKey());
                    return true;
                }
                return false;
            });
        } catch (Exception e) {
            log.error("关闭异常", e);
        }
    }

    // ==================== 异常 ====================
    @OnError
    public void onError(Throwable error, Session session) {
        log.error("WebSocket 异常", error);
    }

    // ==================== 心跳超时检查 ====================
    @Scheduled(fixedRate = 10000)
    public void checkHeartbeat() {
        long now = System.currentTimeMillis();

        for (Long userId : LAST_HEARTBEAT.keySet()) {
            long lastTime = LAST_HEARTBEAT.get(userId);
            if (now - lastTime > HEARTBEAT_TIMEOUT) {
                // 超时下线
                Session session = SESSION_POOL.get(userId);
                close(session);
                SESSION_POOL.remove(userId);
                LAST_HEARTBEAT.remove(userId);
                log.info("心跳超时，用户{} 离线", userId);
            }
        }
    }

    // ==================== 给指定用户发消息 ====================
    public static void sendToUser(Long userId, Object message) {
        Session session = SESSION_POOL.get(userId);
        if (session == null || !session.isOpen()) {
            log.info("用户{} 不在线", userId);
            return;
        }
        try {
            String json = JSONUtil.toJsonStr(message);
            sendText(session, json);
            log.info("发送消息给{}：{}", userId, json);
        } catch (Exception e) {
            log.error("发送失败，用户{}", userId, e);
        }
    }

    private static void sendText(Session session, String json) throws Exception {
        // JSR-356 规定同一 Session 不允许并发写，Basic 和 Async 端点都会抛 IllegalStateException
        synchronized (session) {
            session.getBasicRemote().sendText(json);
        }
    }

    // ==================== 获取在线状态 ====================
    public static short getStatus(Long userId) {
        return (short) (SESSION_POOL.containsKey(userId) ? 1 : 2);
    }

    private void close(Session session) {
        try {
            if (session != null && session.isOpen()) {
                session.close();
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void setApplicationContext(ApplicationContext ac) throws BeansException {
        applicationContext = ac;
    }
}