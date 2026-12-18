package com.tyb.blog.controller;


import com.tyb.blog.constant.JwtClaimsConstant;
import com.tyb.blog.pojo.dto.RegisterDTO;
import com.tyb.blog.pojo.dto.UserDTO;
import com.tyb.blog.pojo.entity.User;
import com.tyb.blog.pojo.vo.ChatAvatar;
import com.tyb.blog.pojo.vo.UserVO;
import com.tyb.blog.properties.JwtProperties;
import com.tyb.blog.result.Result;
import com.tyb.blog.service.UserService;
import com.tyb.blog.tools.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 员工管理
 */
@RestController
@RequestMapping("/auth")
@Slf4j
public class UserController {

    /**
     * 登录
     *
     * @param
     * @return
     */
    @Autowired
    private UserService userService;
    @Autowired
    private JwtProperties jwtProperties;

    @PostMapping("/login")
    public Result<UserVO> login(@RequestBody UserDTO userDTO) {
        log.info("员工登录：{}", userDTO);

        User user=userService.login(userDTO);

        //登录成功后，生成jwt令牌
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.USER_ID, user.getId());
        log.info("用户id为:{}",user.getId());
        String token = JwtUtil.createJWT(
                jwtProperties.getUserSecretKey(),
                jwtProperties.getUserTtl(),
                claims);

        UserVO userVO = UserVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .token(token)
                .build();

        return Result.success(userVO);
    }
    @PutMapping("/change")
    public Result changeUserMessage(@RequestBody User user){
        userService.changeUserMessage(user);
        return Result.success();
    }
    @GetMapping
    public Result<User> getUser(){
        User user=userService.getUserById();
        return Result.success(user);
    }

    @GetMapping("/send")
    public Result send(String phone){
        try {
            return Result.success(userService.sendCode(phone));
        } catch (Exception e) {
            log.error("发送验证码失败", e);
            return Result.fail("验证码发送失败");
        }
    }
    @PostMapping("/verify")
    public Result verifyCode(@RequestParam String phone, @RequestParam String code) {
        boolean result = userService.verifyCode(phone, code);
        if (result) {
            return Result.success();
        } else {
            return Result.fail("验证码错误或已过期");
        }
    }
    @PostMapping("/register")
    public Result register(@RequestBody RegisterDTO registerDTO){
        try {
            userService.register(registerDTO);
            return Result.success("注册成功");
        } catch (IllegalArgumentException e) {
            return Result.fail(e.getMessage());
        }
    }
    @GetMapping("/avatar")
    public Result<ChatAvatar> getAvatar(Long friendId){
        return Result.success(userService.getAvatarById(friendId));
    }

}
