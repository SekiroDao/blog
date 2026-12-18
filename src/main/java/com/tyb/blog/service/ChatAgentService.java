package com.tyb.blog.service;

import com.tyb.blog.pojo.dto.UserIdDTO;
import com.tyb.blog.pojo.entity.MatchCandidate;
import com.tyb.blog.pojo.entity.Message;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

public interface ChatAgentService {
    SseEmitter chatWithAgent(Message message);

    String getOpeningRemarks();

    List<MatchCandidate> matchCandidates(List<MatchCandidate> candidates);

    String getTripPlan(UserIdDTO userIdDTO);
}
