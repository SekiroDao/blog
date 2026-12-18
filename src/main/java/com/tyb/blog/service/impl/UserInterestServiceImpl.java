package com.tyb.blog.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tyb.blog.mapper.UserInterestMapper;
import com.tyb.blog.pojo.entity.UserInterest;
import com.tyb.blog.service.UserInterestService;
import org.elasticsearch.action.bulk.BulkRequest;
import org.elasticsearch.action.bulk.BulkResponse;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.xcontent.XContentType;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class UserInterestServiceImpl extends ServiceImpl<UserInterestMapper, UserInterest> implements UserInterestService {

    @Resource
    private RestHighLevelClient restHighLevelClient;
    private static final String INDEX_NAME = "user_interest_vector_index";
    private static final String OLLAMA_URL = "http://192.168.100.128:11434/api/embeddings";
    // 修正为你服务器真实存在的模型
    private static final String EMBED_MODEL = "znbang/bge:small-zh-v1.5-f16";
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Override
    public void importAllToEs() throws IOException {
        List<UserInterest> list = this.list();
        if(list.isEmpty()) return;
        BulkRequest bulkRequest = new BulkRequest();
        for (UserInterest item : list) {
            String text = item.getInterestTag() + "：" + item.getInterestDesc();
            double[] vec = null;
            try {
                vec = getEmbedding(text);
            } catch (Exception e) {
                System.err.println("生成向量失败，userId:"+item.getUserId()+"，原因:"+e.getMessage());
                continue;
            }
            // 换成HashMap，支持null，并且二次判空
            if(vec == null){
                System.err.println("向量返回null，跳过 userId:"+item.getUserId());
                continue;
            }
            Map<String,Object> doc = new HashMap<>();
            doc.put("userId", item.getUserId());
            doc.put("interestTag", item.getInterestTag());
            doc.put("interestDesc", item.getInterestDesc());
            doc.put("vec", vec);
            IndexRequest indexRequest = new IndexRequest(INDEX_NAME)
                    .id(item.getUserId().toString())
                    .source(JSON.toJSONString(doc), XContentType.JSON);
            bulkRequest.add(indexRequest);
        }
        if(bulkRequest.numberOfActions() <= 0){
            System.out.println("没有可导入的数据");
            return;
        }
        BulkResponse bulkResponse = restHighLevelClient.bulk(bulkRequest, RequestOptions.DEFAULT);
        if(bulkResponse.hasFailures()){
            System.err.println("导入失败：" + bulkResponse.buildFailureMessage());
        }else{
            System.out.println("✅ 同步"+bulkRequest.numberOfActions()+"条带向量数据到ES向量索引");
        }
    }

    private double[] getEmbedding(String text) throws IOException, InterruptedException {
        JSONObject reqBody = new JSONObject();
        reqBody.put("model", EMBED_MODEL);
        reqBody.put("prompt", text);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(OLLAMA_URL))
                .header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(reqBody.toJSONString()))
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        JSONObject resJson = JSON.parseObject(resp.body());
        return resJson.getObject("embedding", double[].class);
    }
}
