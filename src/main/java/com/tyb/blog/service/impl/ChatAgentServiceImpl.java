package com.tyb.blog.service.impl;

import com.alibaba.fastjson2.JSONObject;
import com.tyb.blog.exception.BusinessException;
import com.tyb.blog.mapper.AddressMapper;
import com.tyb.blog.pojo.dto.UserIdDTO;
import com.tyb.blog.pojo.entity.MatchCandidate;
import com.tyb.blog.pojo.entity.Message;
import com.tyb.blog.service.ChatAgentService;
import com.tyb.blog.tools.BaseContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;


@Service
public class ChatAgentServiceImpl implements ChatAgentService {
    private final WebClient webClient = WebClient.create();
    @Autowired
    private RestTemplate restTemplate;
    @Autowired
    private AddressMapper addressMapper;

    @Value("${amap.key}")
    private String amapKey;

    // 容器里 agent 不在 localhost，要指向 compose 的服务名
    @Value("${agent.base-url:http://localhost:8000}")
    private String agentBaseUrl;
    @Override
    public SseEmitter chatWithAgent(@RequestBody Message message) {
        SseEmitter emitter = new SseEmitter(-1L);
        AtomicBoolean closed = new AtomicBoolean(false);

        // user_id 不再由 Java 传给 Python：Python 侧从 Authorization 头验签后自行解析，
        // 请求体里的 user_id 一律不采信，避免拿到别人的 token 就能读别人的长期记忆。
        // WebClient 的 subscribe 是异步的，token 必须在 servlet 线程上先取出来，
        // 否则回调里再读 ThreadLocal 已经不在同一个线程了
        String token = BaseContext.getToken();

        Disposable subscription = webClient.post()
                .uri(agentBaseUrl + "/article/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .bodyValue(Map.of("content", message.getContent()))
                .accept(MediaType.TEXT_EVENT_STREAM)
                .retrieve()
                .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {})
                .doOnNext(event -> {
                    String data = event.data();
                    if (data == null || closed.get()) {
                        return;
                    }
                    try {
                        // 发字节而非字符串：StringHttpMessageConverter 只认响应头里的 Content-Type，
                        // 首次 flush 后头变空，会退回 ISO-8859-1 把中文写成 ?
                        emitter.send(SseEmitter.event().data(data.getBytes(StandardCharsets.UTF_8)));
                    } catch (Exception e) {
                        if (closed.compareAndSet(false, true)) {
                            emitter.completeWithError(e);
                        }
                    }
                })
                .doOnComplete(() -> {
                    if (closed.compareAndSet(false, true)) emitter.complete();
                })
                .doOnError(err -> {
                    if (closed.compareAndSet(false, true)) emitter.completeWithError(err);
                })
                .subscribe();

        emitter.onCompletion(() -> { closed.set(true); subscription.dispose(); });
        emitter.onTimeout(() -> { closed.set(true); subscription.dispose(); });
        emitter.onError(t -> { closed.set(true); subscription.dispose(); });

        return emitter;
    }





    @Override
    public String getOpeningRemarks() {

        String result = webClient.get()  // 用 get 而不是 post
                .uri(agentBaseUrl + "/article/remarks")
                .retrieve()
                .bodyToMono(String.class)  // 接收字符串
                .block();  // 同步等待结果，直接拿到 String

        return result.replaceAll("\\\\n", "\n")  // 把 \\n 还原成 \n
                .replaceAll("\"", "")      // 去掉所有双引号
                .trim();
    }

    @Override
    public List<MatchCandidate> matchCandidates(List<MatchCandidate> candidates) {


        return List.of();
    }

    @Override
    public String getTripPlan(UserIdDTO userIdDTO) {
        Long userId=userIdDTO.getUserId();
        String address=addressMapper.getAddress(userId);
        // 2. 第一步：地理编码，地址转经纬度
        String geoUrl = "https://restapi.amap.com/v3/geocode/geo?key={key}&address={addr}";
        String geoJson = restTemplate.getForObject(geoUrl, String.class, amapKey, address);
        JSONObject geoObj = JSONObject.parseObject(geoJson);
        if(!"1".equals(geoObj.getString("status"))){
            throw new BusinessException(500,"地址解析失败："+geoObj.getString("info"));
        }
        // 取第一个结果的location
        String location = geoObj.getJSONArray("geocodes").getJSONObject(0).getString("location");

        // 3. 第二步：用经纬度搜周边风景区 110101=风景区
        String poiUrl = "https://restapi.amap.com/v5/place/around?key={key}&location={loc}&radius=5000&types=110101";
        String poiJson = restTemplate.getForObject(poiUrl, String.class, amapKey, location);
        JSONObject poiObj = JSONObject.parseObject(poiJson);
        if(!"1".equals(poiObj.getString("status"))){
            throw new BusinessException(500,"景点搜索失败："+poiObj.getString("info"));
        }

        // 4. 拼接结果文本返回给Python
        StringBuilder sb = new StringBuilder();
        sb.append("基于你的地址【").append(address).append("】，为你推荐周边景点：\n");
        for (Object o : poiObj.getJSONArray("pois")) {
            JSONObject p = (JSONObject) o;
            sb.append("- ")
                    .append(p.getString("name"))
                    .append(" | ")
                    .append(p.getString("address"))
                    .append("\n");
        }
        return sb.toString();
    }


}
