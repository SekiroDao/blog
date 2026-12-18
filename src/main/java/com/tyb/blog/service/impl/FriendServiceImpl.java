package com.tyb.blog.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tyb.blog.exception.BusinessException;
import com.tyb.blog.mapper.ChatMessageMapper;
import com.tyb.blog.mapper.FriendMapper;
import com.tyb.blog.mapper.UserMapper;
import com.tyb.blog.pojo.dto.FriendExistDTO;
import com.tyb.blog.pojo.dto.FriendRequestDTO;

import com.tyb.blog.pojo.entity.*;
import com.tyb.blog.pojo.vo.FriendVO;
import com.tyb.blog.pojo.vo.RequestVO;
import com.tyb.blog.pojo.vo.StatusVO;
import com.tyb.blog.result.Result;
import com.tyb.blog.service.FriendService;
import com.tyb.blog.service.UserService;
import com.tyb.blog.tools.BaseContext;
import com.tyb.blog.websocket.WebSocketServer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class FriendServiceImpl extends ServiceImpl<FriendMapper, UserApply> implements FriendService {
    @Autowired
    private FriendMapper friendMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private UserService userService;
    @Autowired
    private ChatMessageMapper chatMessageMapper;

    @Override
    public Result friendExistence(FriendExistDTO friendExistDTO) {
        if (friendExistDTO==null){
            return Result.fail("输入为空");
        }
        if (BaseContext.getCurrentId().equals(friendExistDTO.getTargetUserId())) {
            return Result.fail("不能添加自己为好友");
        }

        String FRIEND_EXIST_KEY="user:"+friendExistDTO.getTargetUserId();
        Object nickname = stringRedisTemplate.opsForHash().get(FRIEND_EXIST_KEY, "nickname");
        if (nickname!=null){
            String userName = nickname.toString();

            if (friendExistDTO.getNickname().equals(userName)){
                return Result.success();
            }
            return Result.fail("昵称不能为空");
        }
        User user = userMapper.selectById(friendExistDTO.getTargetUserId());
        if (user==null){
            return Result.fail("没有此用户");
        }
        if (user.getNickname().equals(friendExistDTO.getNickname())){
            return Result.success();
        }

        return Result.fail("没有此用户");
    }

    @Transactional(rollbackFor = RuntimeException.class)
    @Override
    public void sendRequest(FriendRequestDTO friendRequestDTO) {
        Long applyUserId= BaseContext.getCurrentId();
        log.info("【好友申请】申请人ID: {}, 目标用户ID: {}", applyUserId, friendRequestDTO.getTargetUserId());
        Object nickname = stringRedisTemplate.opsForHash().get("user:" + applyUserId, "nickname");
        Object avatar = stringRedisTemplate.opsForHash().get("user:" + applyUserId, "avatar");


        if (friendRequestDTO==null){
            throw new RuntimeException("信息为空");
        }
        if (nickname!=null&&avatar!=null){
           saveAndSend(friendRequestDTO,nickname,applyUserId,avatar);
           return;
        }

        QueryWrapper<User> queryWrapper=new QueryWrapper<>();
        queryWrapper
                .eq("id",friendRequestDTO.getTargetUserId());
        User user = userMapper.selectOne(queryWrapper);
        String nicknameBySql = user.getNickname();
        String avatarBySql=user.getAvatar();
        saveAndSend(friendRequestDTO,nicknameBySql,applyUserId,avatarBySql);

    }


    @Transactional(rollbackFor = RuntimeException.class)
    public void saveAndSend(FriendRequestDTO friendRequestDTO,Object nickname,Long applyUserId,Object avatar){
        Long targetUserId = friendRequestDTO.getTargetUserId();
        LambdaQueryWrapper<UserApply> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(UserApply::getApplyUserId, applyUserId)
                .eq(UserApply::getTargetUserId, targetUserId)
                .eq(UserApply::getApplyStatus, (short) 0); // 0=待处理
        if (friendMapper.selectCount(wrapper) > 0) {
            throw new BusinessException("已发送过申请，请等待对方处理");
        }
        String requestMessage = friendRequestDTO.getApplyRemark();
        String nickName = nickname.toString();
        UserApply userApply=new UserApply();
        userApply.setApplyRemark(requestMessage);
        userApply.setApplyUserId(applyUserId);
        userApply.setApplyUserNickname(nickName);
        userApply.setTargetUserId(targetUserId);
        userApply.setApplyStatus((short)0);
        userApply.setCreateTime(LocalDateTime.now());
        userApply.setApplyType("apply_request");
        friendMapper.insert(userApply);

        WebSocketServer.sendToUser(targetUserId,userApply);
    }

    @Transactional(rollbackFor = RuntimeException.class)
    @Override
    public void acceptRequest(DealRequest dealRequest) {
        short applyStatus = dealRequest.getApplyStatus();
        Long targetUserId=BaseContext.getCurrentId();
        dealRequest.setTargetUserId(targetUserId);
        if (applyStatus==1){
            User applyUser = userService.getUserById(dealRequest.getApplyId());
            User targetUser = userService.getUserById(targetUserId);
            UserFriend userFriendApply=new UserFriend();
            UserFriend userFriendTarget=new UserFriend();
            userFriendApply.setFriendAvatar(targetUser.getAvatar());
            userFriendApply.setFriendNickname(targetUser.getNickname());
            userFriendApply.setFriendId(targetUser.getId());
            userFriendApply.setUserId(applyUser.getId());
            userFriendApply.setCreateTime(LocalDateTime.now());

            userFriendTarget.setFriendAvatar(applyUser.getAvatar());
            userFriendTarget.setFriendNickname(applyUser.getNickname());
            userFriendApply.setCreateTime(LocalDateTime.now());
            userFriendTarget.setFriendId(applyUser.getId());
            userFriendTarget.setUserId(targetUser.getId());



            friendMapper.insertUserFriend(userFriendApply);
            friendMapper.insertUserFriend(userFriendTarget);
        }
        LambdaQueryWrapper<UserApply> userApplyLambdaQueryWrapper = new LambdaQueryWrapper<>();
        userApplyLambdaQueryWrapper
                .eq(UserApply::getApplyUserId,dealRequest.getApplyId())
                .eq(UserApply::getTargetUserId,dealRequest.getTargetUserId());
        friendMapper.delete(userApplyLambdaQueryWrapper);
        WebSocketServer.sendToUser(dealRequest.getTargetUserId(), dealRequest);
    }

    @Override
    public Long getFriendCount() {
        Long userId = BaseContext.getCurrentId();
        return friendMapper.getCount(userId);
    }

    @Override
    public List<FriendVO> getFriendList() {
        Long userId = BaseContext.getCurrentId();
        List<User> users = friendMapper.getUsers(userId);
        List<FriendVO>list=new ArrayList<>();
        for (User user : users) {
            FriendVO friendVO = new FriendVO();
            friendVO.setLastMessage(null);
            friendVO.setNickname(user.getNickname());
            friendVO.setAvatar(user.getAvatar());
            friendVO.setFriendId(user.getId());
            friendVO.setLastMessageTime(null);
            list.add(friendVO);
        }
        return list;
    }

    @Override
    public RequestVO getRequestVO() {
        RequestVO requestVO=new RequestVO();
        Long userId=BaseContext.getCurrentId();
        QueryWrapper<UserApply> queryWrapper=new QueryWrapper<>();
        queryWrapper.eq("target_user_id",userId);
        Long count = friendMapper.selectCount(queryWrapper);
        List<UserApply> userApplies = friendMapper.selectList(queryWrapper);
        requestVO.setCount(count);
        requestVO.setList(userApplies);
        return requestVO;
    }
    public void sendStatusToFriend(Long userId){
        List<Long> friendIdList = friendMapper.getFriendId(userId);
        for (Long l : friendIdList) {
            Map<String, Object> msg = new HashMap<>();
            msg.put("type", "friendStatus");
            msg.put("friendId", userId);
            msg.put("status", true);
            WebSocketServer.sendToUser(l,msg);
        }
    }

    @Override
    public List<StatusVO> getStatus() {
        Long userId=BaseContext.getCurrentId();
        List<Long> friendIds = friendMapper.getFriendId(userId);
        ArrayList<StatusVO> list=new ArrayList<>();
        for (Long friendId : friendIds) {
            StatusVO statusVO=new StatusVO();
            short flag=WebSocketServer.getStatus(friendId);
            statusVO.setFriendId(friendId);
            if (flag==1){
                statusVO.setStatus(true);
            }else {
                statusVO.setStatus(false);
            }
            list.add(statusVO);
        }
        return list;
    }

    @Transactional(rollbackFor = RuntimeException.class)
    @Override
    public void chatWithFriend(ChatMessage chatmessage) {
        Long userId = BaseContext.getCurrentId();
        chatmessage.setUserId(userId);
        chatmessage.setCreateTime(LocalDateTime.now());
        chatMessageMapper.insert(chatmessage);
        Map<String,String> map=new HashMap<>();
        map.put("id",String.valueOf(chatmessage.getId()));
        map.put("userId",String.valueOf(chatmessage.getUserId()));
        map.put("targetUserId",String.valueOf(chatmessage.getTargetUserId()));
        map.put("content",chatmessage.getContent());
        map.put("createTime",chatmessage.getCreateTime().toString());
        Long targetUserId = chatmessage.getTargetUserId();
        String key = buildChatKey(userId, targetUserId);
        stringRedisTemplate.opsForList().leftPush(key, JSON.toJSONString(map));
        WebSocketServer.sendToUser(targetUserId,chatmessage);
    }

    @Override
    public List<ChatMessage> getChatMessage(Long targetUserId) {
        Long userId=BaseContext.getCurrentId();
        ChatMessage chatMessage=new ChatMessage();
        String key = buildChatKey(userId, targetUserId);
        List<String> list = stringRedisTemplate.opsForList().range(key, 0, -1);
        if (list==null){
            throw new RuntimeException("redis数据读取错误");
        }
        List<ChatMessage> chatList = list.stream().map(s -> JSON.parseObject(s, ChatMessage.class)).collect(Collectors.toList());

        return chatList;
    }
    private String buildChatKey(Long userId, Long targetUserId) {
        return userId < targetUserId
                ? "chat:msg:" + userId + ":" + targetUserId
                : "chat:msg:" + targetUserId + ":" + userId;
    }


}
