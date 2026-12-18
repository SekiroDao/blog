package com.tyb.blog.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.tyb.blog.pojo.dto.FriendExistDTO;
import com.tyb.blog.pojo.dto.FriendRequestDTO;
import com.tyb.blog.pojo.entity.ChatMessage;
import com.tyb.blog.pojo.entity.DealRequest;
import com.tyb.blog.pojo.entity.UserApply;
import com.tyb.blog.pojo.vo.FriendVO;
import com.tyb.blog.pojo.vo.RequestVO;
import com.tyb.blog.pojo.vo.StatusVO;
import com.tyb.blog.result.Result;

import java.util.List;

public interface FriendService extends IService<UserApply> {
    Result friendExistence(FriendExistDTO friendExistDTO);

    void sendRequest(FriendRequestDTO friendRequestDTO);

    void saveAndSend(FriendRequestDTO friendRequestDTO,Object nickname,Long applyUserId,Object avatar);

    void acceptRequest(DealRequest dealRequest);


    Long getFriendCount();

    List<FriendVO> getFriendList();

    RequestVO getRequestVO();
    void sendStatusToFriend(Long userId);

    List<StatusVO> getStatus();

    void chatWithFriend(ChatMessage chatmessage);

    List<ChatMessage> getChatMessage(Long targetUserId);
}
