package com.tyb.blog.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.tyb.blog.pojo.dto.RegisterDTO;
import com.tyb.blog.pojo.dto.UserDTO;
import com.tyb.blog.pojo.entity.User;
import com.tyb.blog.pojo.vo.ChatAvatar;


public interface UserService extends IService<User> {
    User login(UserDTO userDTO);

    void changeUserMessage(User user);

    User getUserById();

    /**
     * 发送短信验证码
     * @param phone 手机号
     * @return 发送结果
     */
    String sendCode(String phone);

    /**
     * 校验验证码
     * @param phone 手机号
     * @param code 验证码
     * @return 校验结果
     */
    boolean verifyCode(String phone, String code);

    /**
     * 删除验证码（校验通过后销毁）
     * @param phone 手机号
     */
    void deleteCode(String phone);
    void register(RegisterDTO registerDTO);
    User getUserById(Long id);

    ChatAvatar getAvatarById(Long userId);
}
