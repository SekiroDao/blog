package com.tyb.blog.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tyb.blog.config.SmsCodeProperties;
import com.tyb.blog.mapper.UserMapper;
import com.tyb.blog.pojo.dto.RegisterDTO;
import com.tyb.blog.pojo.dto.UserDTO;
import com.tyb.blog.pojo.entity.User;
import com.tyb.blog.pojo.vo.ChatAvatar;
import com.tyb.blog.service.UserService;
import com.tyb.blog.tools.BaseContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final UserMapper userMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final SmsCodeProperties smsCodeProperties;
    private final BCryptPasswordEncoder passwordEncoder;

    @Value("${aliyun.sms.access-key-id}")
    private String accessKeyId;
    @Value("${aliyun.sms.access-key-secret}")
    private String accessKeySecret;
    @Value("${aliyun.sms.sign-name}")
    private String signName;
    @Value("${aliyun.sms.template-code}")
    private String templateCode;

    private static final String CODE_KEY_PREFIX = "sms:code:";
    private static final String SEND_LIMIT_KEY_PREFIX = "sms:limit:";
    private static final String USER_CACHE_KEY = "user:info:";
    // 最近登录时间 ZSET：member=userId，score=登录时间戳。StatsController 按 score 区间统计近七天活跃用户
    private static final String LOGIN_ZSET_KEY = "user:lastLogin";
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final long USER_CACHE_TTL = 30;

    public UserServiceImpl(UserMapper userMapper,
                           StringRedisTemplate stringRedisTemplate,
                           SmsCodeProperties smsCodeProperties,
                           BCryptPasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.stringRedisTemplate = stringRedisTemplate;
        this.smsCodeProperties = smsCodeProperties;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public User login(UserDTO userDTO) {
        String username = userDTO.getUsername();
        String password = userDTO.getPassword();

        User user = lambdaQuery().eq(User::getUsername, username).one();
        if (user == null) {
            throw new UsernameNotFoundException("账号不存在");
        }

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BadCredentialsException("密码错误");
        }

        stringRedisTemplate.opsForZSet()
                .add(LOGIN_ZSET_KEY, user.getId().toString(), System.currentTimeMillis());

        return user;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeUserMessage(User user) {
        Long userId = BaseContext.getCurrentId();

        LambdaUpdateWrapper<User> wrapper = new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(User::getAvatar, user.getAvatar())
                .set(User::getNickname, user.getNickname())
                .set(User::getEmail, user.getEmail())
                .set(User::getProfile, user.getProfile())
                .set(User::getPosition, user.getPosition())
                .set(User::getLocation, user.getLocation())
                .set(User::getWebsite, user.getWebsite())
                .set(User::getGithub, user.getGithub());

        this.update(wrapper);

        // 文章作者、评论昵称、好友申请读的都是 user:{id}，而它只在注册时写过，
        // 不同步的话改完资料永远显示旧值。读它的 getUserById(Long) 没有 DB 回退，
        // 所以字段只能覆盖、不能删
        Map<String, String> userCache = new HashMap<>();
        if (user.getNickname() != null) {
            userCache.put("nickname", user.getNickname());
        }
        if (user.getAvatar() != null) {
            userCache.put("avatar", user.getAvatar());
        }
        if (!userCache.isEmpty()) {
            stringRedisTemplate.opsForHash().putAll("user:" + userId, userCache);
        }
        stringRedisTemplate.delete(USER_CACHE_KEY + userId);
    }

    @Override
    public User getUserById() {
        Long userId = BaseContext.getCurrentId();
        String key = USER_CACHE_KEY + userId;

        // ✅ 修复1：Hash类型缓存，保持类型一致
        Map<Object, Object> map = stringRedisTemplate.opsForHash().entries(key);
        if (!map.isEmpty()) {
            User user = new User();
            BeanUtil.fillBeanWithMap(map, user, true);
            return user;
        }

        User user = getById(userId);
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }

        // ✅ 修复2：用Hash存对象，不再用Value存Map，彻底解决类型错误
        Map<String, Object> cacheMap = BeanUtil.beanToMap(user, false, true);
        stringRedisTemplate.opsForHash().putAll(key, cacheMap);
        stringRedisTemplate.expire(key, USER_CACHE_TTL, TimeUnit.MINUTES);

        return user;
    }

    // ✅ 修复3：返回值改为String，和接口一致，生成6位验证码返回前端
    @Override
    public String sendCode(String phone) {
        if (!isValidPhone(phone)) {
            throw new IllegalArgumentException("手机号格式不正确");
        }

        String limitKey = SEND_LIMIT_KEY_PREFIX + phone;
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(limitKey))) {
            throw new RuntimeException("发送过于频繁，请1分钟后再试");
        }

        // 生成6位随机验证码
        String code = RandomUtil.randomNumbers(6);
        log.info("【验证码】手机号：{}，验证码：{}", phone, code);

        // 存入Redis，5分钟有效
        stringRedisTemplate.opsForValue().set(CODE_KEY_PREFIX + phone, code, 5, TimeUnit.MINUTES);
        // 1分钟限流
        stringRedisTemplate.opsForValue().set(limitKey, "1", 1, TimeUnit.MINUTES);

        // 直接返回验证码给前端
        return code;
    }

    @Override
    public boolean verifyCode(String phone, String code) {
        if (!isValidPhone(phone) || !StringUtils.hasText(code)) {
            return false;
        }

        String redisCode = stringRedisTemplate.opsForValue().get(CODE_KEY_PREFIX + phone);
        // 只验证，不删除！
        return code.equals(redisCode);
    }

    @Override
    public void deleteCode(String phone) {
        stringRedisTemplate.delete(CODE_KEY_PREFIX + phone);
        stringRedisTemplate.delete(SEND_LIMIT_KEY_PREFIX + phone);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void register(RegisterDTO dto) {
        validateRegisterInfo(dto.getUsername(), dto.getPassword(), dto.getConfirmPassword());

        // 校验验证码（只验证，不删除）
        if (!verifyCode(dto.getPhone(), dto.getCode())) {
            throw new RuntimeException("验证码错误或已过期");
        }

        if (lambdaQuery().eq(User::getPhone, dto.getPhone()).exists()) {
            throw new IllegalArgumentException("该手机号已注册");
        }

        String encodedPwd = passwordEncoder.encode(dto.getPassword());

        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(encodedPwd);
        user.setPhone(dto.getPhone());
        user.setNickname("用户" + RandomUtil.randomString(6));
        user.setCreateTime(LocalDateTime.now());
        user.setAvatar("https://tyb-java.oss-cn-beijing.aliyuncs.com/a0de7651-42aa-4784-9f43-647148f8fce5.png");

        save(user);

        // ===========================
        // ✅ 正确存入 Redis（全部转字符串）
        // ===========================
        Map<String, String> map = new HashMap<>();
        map.put("id", user.getId().toString());
        map.put("username", user.getUsername());
        map.put("password", user.getPassword());
        map.put("phone", user.getPhone());
        map.put("nickname", user.getNickname());
        map.put("createTime", user.getCreateTime().toString());
        map.put("avatar", "https://tyb-java.oss-cn-beijing.aliyuncs.com/a0de7651-42aa-4784-9f43-647148f8fce5.png");
        stringRedisTemplate.opsForHash().putAll("user:" + user.getId(), map);

        log.info("用户注册成功：{}", dto.getUsername());
    }

    private void validateRegisterInfo(String username, String password, String confirmPwd) {
        if (!StringUtils.hasLength(username) || username.length() < 3 || username.length() > 20) {
            throw new IllegalArgumentException("用户名长度必须为3-20个字符");
        }
        if (!username.matches("^[a-zA-Z0-9\\u4e00-\\u9fa5_]+$")) {
            throw new IllegalArgumentException("用户名不能包含特殊字符");
        }
        if (lambdaQuery().eq(User::getUsername, username).exists()) {
            throw new IllegalArgumentException("用户名已存在，请更换");
        }

        if (!StringUtils.hasLength(password) || password.length() < 8) {
            throw new IllegalArgumentException("密码长度不能少于8位");
        }
        boolean hasLetter = password.matches(".*[a-zA-Z].*");
        boolean hasDigit = password.matches(".*\\d.*");
        if (!hasLetter || !hasDigit) {
            throw new IllegalArgumentException("密码必须包含字母和数字");
        }

        if (!password.equals(confirmPwd)) {
            throw new IllegalArgumentException("两次输入的密码不一致");
        }
    }

    private boolean isValidPhone(String phone) {
        return StringUtils.hasLength(phone) && PHONE_PATTERN.matcher(phone).matches();
    }
    public User getUserById(Long id){
        Map<Object, Object> userMap = stringRedisTemplate.opsForHash().entries("user:" + id);
        User user=new User();
        BeanUtil.fillBeanWithMap(userMap,user,false);
        return user;
    }

    @Override
    public ChatAvatar getAvatarById(Long userId) {
        log.info("接收到的userId为{}",userId);
        ChatAvatar chatAvatar = new ChatAvatar();
        Long myUserId = BaseContext.getCurrentId();
       /* Object avatar = stringRedisTemplate.opsForHash().get("user:" + userId, "avatar");
        Object myAvatar=stringRedisTemplate.opsForHash().get("user:" + myUserId,"avatar");
        if (avatar!=null&&myAvatar!=null){

            chatAvatar.setMyAvatar(myAvatar.toString());
            chatAvatar.setTargetAvatar(avatar.toString());
            return chatAvatar;
        }*/
        User user = userMapper.selectById(userId);
        User Me=userMapper.selectById(myUserId);
        chatAvatar.setTargetAvatar(user.getAvatar());
        chatAvatar.setMyAvatar(Me.getAvatar());
        return chatAvatar;
    }
}