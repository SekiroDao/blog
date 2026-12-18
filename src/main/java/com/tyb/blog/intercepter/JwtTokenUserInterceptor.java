package com.tyb.blog.intercepter;

import com.alibaba.fastjson.JSON;
import com.tyb.blog.constant.JwtClaimsConstant;
import com.tyb.blog.properties.JwtProperties;
import com.tyb.blog.tools.BaseContext;
import com.tyb.blog.tools.JwtUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

@Component
@Slf4j
public class JwtTokenUserInterceptor implements HandlerInterceptor {

    @Autowired
    private JwtProperties jwtProperties;

    // 统一返回结果内部实体
    @Data
    static class ResultVO {
        private Integer code;
        private String msg;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 非接口方法直接放行
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }

        // 设置响应编码
        response.setContentType("application/json;charset=UTF-8");

        // 1.获取token
        String token = request.getHeader(jwtProperties.getUserTokenName());
        if (token == null || token.isEmpty()) {
            token = request.getParameter(jwtProperties.getUserTokenName());
        }

        // Token为空
        if (token == null || token.isEmpty()) {
            writeResponse(response, 401, "未登录，请先登录");
            return false;
        }

        try {
            // 解析JWT
            Claims claims = JwtUtil.parseJWT(jwtProperties.getUserSecretKey(), token);
            Long userId = Long.valueOf(claims.get(JwtClaimsConstant.USER_ID).toString());
            BaseContext.setCurrentId(userId);
            BaseContext.setToken(token);
            return true;
        } catch (ExpiredJwtException e) {
            // Token 过期专属提示
            log.error("Token已过期");
            writeResponse(response, 401, "登录已过期，请重新登录");
            return false;
        } catch (Exception e) {
            // Token非法/篡改
            log.error("Token校验失败");
            writeResponse(response, 401, "身份认证失败，请重新登录");
            return false;
        }
    }
    //防止串号
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        BaseContext.removeCurrentId();
        BaseContext.removeToken();
    }

    /**
     * 输出JSON响应给前端
     */
    private void writeResponse(HttpServletResponse response, int code, String msg) throws IOException {
        ResultVO vo = new ResultVO();
        vo.setCode(code);
        vo.setMsg(msg);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.getWriter().write(JSON.toJSONString(vo));
    }
}