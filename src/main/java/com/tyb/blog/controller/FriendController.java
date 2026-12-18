package com.tyb.blog.controller;

import com.tyb.blog.pojo.dto.FriendExistDTO;
import com.tyb.blog.pojo.dto.FriendRequestDTO;
import com.tyb.blog.pojo.entity.ChatMessage;
import com.tyb.blog.pojo.entity.DealRequest;
import com.tyb.blog.pojo.vo.FriendVO;
import com.tyb.blog.pojo.vo.RequestVO;
import com.tyb.blog.result.Result;
import com.tyb.blog.service.FriendService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/friend")
@Slf4j
public class FriendController {
    @Autowired
    private FriendService friendServicel;

    @GetMapping("/exist")
    public Result friendExistence(@RequestParam Long targetUserId,@RequestParam String nickname){
        FriendExistDTO friendExistDTO=new FriendExistDTO();
        friendExistDTO.setNickname(nickname);
        friendExistDTO.setTargetUserId(targetUserId);
        return Result.success(friendServicel.friendExistence(friendExistDTO));
    }


    @PostMapping("/request")
    public Result friendRequest(@RequestBody FriendRequestDTO friendRequestDTO){
        friendServicel.sendRequest(friendRequestDTO);
        return Result.success();
    }
    @PostMapping("/accept")
    public Result acceptRequest(@RequestBody DealRequest dealRequest){
        friendServicel.acceptRequest(dealRequest);
        return Result.success();
    }
    @GetMapping("/count")
    public Result<Long> getFriendCount() {
        Long count = friendServicel.getFriendCount();
        if (count != null) {
            return Result.success(count);
        } else {
            return Result.fail("后台数据错误");
        }

    }
    @GetMapping("/list")
    public Result<List> getFriendList(){
        List<FriendVO> list=friendServicel.getFriendList();
        return Result.success(list);
    }

    @GetMapping("/request/list")
    public Result<RequestVO> getRequestCount(){
        RequestVO requestVO=friendServicel.getRequestVO();
        return Result.success(requestVO);
    }
    @GetMapping("/status")
    public Result<List> getStatus(){
        return Result.success(friendServicel.getStatus());
    }

    @PostMapping("/chat")
    public Result chat(@RequestBody ChatMessage chatmessage){
        friendServicel.chatWithFriend(chatmessage);
        return Result.success();
    }

    @GetMapping("/chat/message")
    public Result<List> getChatMessage(Long friendId){
        List<ChatMessage> list=friendServicel.getChatMessage(friendId);
        return Result.success(list);
    }

}
