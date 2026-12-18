package com.tyb.blog.controller;

import com.tyb.blog.pojo.dto.UserIdDTO;
import com.tyb.blog.pojo.entity.MatchCandidate;
import com.tyb.blog.pojo.entity.Message;
import com.tyb.blog.result.Result;
import com.tyb.blog.service.ChatAgentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/agent")
@Slf4j
public class AgentController {
    @Autowired
    private ChatAgentService chatAgentService;


    @PostMapping("/chat")
    public SseEmitter chatWithAgent(@RequestBody Message message){
        return chatAgentService.chatWithAgent(message);
    }

    @GetMapping("/remarks")
    public Result<String> getOpeningRemarks(){
        return Result.success(chatAgentService.getOpeningRemarks());
    }

    /*@PostMapping("/match")
    public Result<> matchSimilarUsers(@RequestBody List<MatchCandidate> candidates ){
        List<MatchCandidate> candidatesList=chatAgentService.matchCandidates(candidates);
    }*/
    @PostMapping("/trip")
    public Result<String> getShortTripPlan(@RequestBody UserIdDTO userIdDTO){

        return Result.success(chatAgentService.getTripPlan(userIdDTO));
    }
}
