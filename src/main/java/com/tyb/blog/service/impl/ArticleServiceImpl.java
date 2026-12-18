package com.tyb.blog.service.impl;


import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import com.tyb.blog.mapper.ArticleMapper;
import com.tyb.blog.mapper.CommentMapper;
import com.tyb.blog.mapper.UserMapper;
import com.tyb.blog.pojo.dto.ArticleDTO;
import com.tyb.blog.pojo.entity.Article;
import com.tyb.blog.pojo.entity.Comment;
import com.tyb.blog.pojo.entity.User;
import com.tyb.blog.pojo.vo.ArticleVO;
import com.tyb.blog.pojo.vo.CommentVO;
import com.tyb.blog.pojo.vo.LookArticleVO;
import com.tyb.blog.service.ArticleService;
import com.tyb.blog.tools.BaseContext;

import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.tyb.blog.constant.ArticleConstant.ARTICLE_COMMENT_LOCK;
import static com.tyb.blog.constant.ArticleConstant.HOT_ARTICLE_KEY;

@Slf4j
@Service
public class ArticleServiceImpl extends ServiceImpl<ArticleMapper,Article> implements ArticleService {
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Autowired
    private ArticleMapper articleMapper;
    @Autowired
    private RedissonClient redissonClient;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private CommentMapper commentMapper;
    @Autowired
    private UserMapper userMapper;

    @Autowired
    private Queue queue;

    private final WebClient webClient = WebClient.create();

    private Map<String, SseEmitter> emitterMap = new ConcurrentHashMap<>();



    @RabbitListener(queues = "async.save.db.queue")
    public void asyncUpdateView(Article article) {
        LambdaUpdateWrapper<Article> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(Article::getId, article.getId())
                .set(Article::getViewCount, article.getViewCount());

        articleMapper.update(null, wrapper);

    }
   /* @RabbitListener(queues = "async.save.db.insertComment.queue")
    public void asyncInsertComment(Comment comment) {
        commentMapper.insert(comment);





        LambdaUpdateWrapper<Article> updateWrapper = new LambdaUpdateWrapper<>();
        // 指定要更新的文章ID
        updateWrapper.eq(Article::getId, comment.getArticleId());
        // commentCount 字段自增 1
        updateWrapper.setSql("comment_count = comment_count + 1");
        Map<Object, Object> map = stringRedisTemplate.opsForHash().entries("article:" +comment.getArticleId()   );

    }*/

    private static final String LIKE_KEY_PREFIX = "like:article:";
    private static final DefaultRedisScript<List> INCR_VIEW_SCRIPT;

    static {
        INCR_VIEW_SCRIPT = new DefaultRedisScript<>();
        // 关键：加载 lua 文件
        INCR_VIEW_SCRIPT.setLocation(new ClassPathResource("View.lua"));
        INCR_VIEW_SCRIPT.setResultType(List.class); // 返回值是数字
    }

    /**
     * 增加浏览量和返回文章数据
     */
    @Override
    public List<Object> incrementViewCount(Long articleId) {

        return stringRedisTemplate.execute(
                INCR_VIEW_SCRIPT,
                Collections.emptyList(),
                articleId.toString()
               /* userId.toString(),
                viewDate*/

        );
    }
//预热的方法
    @Override
    public void preheatAllArticles() {
        List<LookArticleVO> hotArticle = getHotArticle();
        if (hotArticle.isEmpty()){
            return;
        }

        for (LookArticleVO article : hotArticle) {
            Long articleId = article.getId();
            Article newArticle = articleMapper.selectById(articleId);
            if (newArticle == null) {
                continue;
            }
            long count = commentMapper.selectCount(
                    new LambdaQueryWrapper<Comment>()
                            .eq(Comment::getArticleId, articleId)
            );
            Map<String, String> map = Map.of(
                    "id",String.valueOf(newArticle.getId()),
                    "user_id", String.valueOf(newArticle.getUserId()),
                    "title", newArticle.getTitle(),
                    "content", newArticle.getContent(),
                    "like_count", String.valueOf(newArticle.getLikeCount()),
                    "view_count", String.valueOf(newArticle.getViewCount()),
                    "create_time", newArticle.getCreateTime().toString(),
                    "image", article.getImage(),
                    "contentCount",String.valueOf(count)
            );
            stringRedisTemplate.opsForHash().putAll("article:"+articleId, map);

        }


    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void insertComment(Comment comment) {
        if (comment==null){
            throw new RuntimeException("评论失败");
        }
        RLock lock = redissonClient.getLock(ARTICLE_COMMENT_LOCK+comment.getArticleId());
        lock.lock(10, TimeUnit.SECONDS);
        try {
            Long userId = BaseContext.getCurrentId();
            Map<Object, Object> userMap = stringRedisTemplate.opsForHash()
                    .entries("user:" + userId);
            User user=new User();
            BeanUtil.fillBeanWithMap(userMap,user,false);
            Long articleId=comment.getArticleId();
            comment.setUserId(userId);
            comment.setCreateTime(LocalDateTime.now());
            comment.setLikeCount(0L);
            comment.setNickname(user.getNickname());
            commentMapper.insert(comment);
            LambdaUpdateWrapper<Article> updateWrapper = new LambdaUpdateWrapper<>();

            updateWrapper.eq(Article::getId, comment.getArticleId());

            updateWrapper.setSql("comment_count = comment_count + 1");
            Article article = articleMapper.selectById(articleId);
            articleMapper.update(article,updateWrapper);
            Integer viewCount = article.getViewCount();
            Map<String,String> commentMap=Map.of(
                    "commentId",String.valueOf(comment.getId()),
                    "userId",String.valueOf(userId),
                    "content",String.valueOf(comment.getContent()),
                    "articleId",String.valueOf(comment.getArticleId()),
                    "likeCount",String.valueOf(0),
                    "createTime",comment.getCreateTime().toString(),
                    "nickname",String.valueOf(user.getNickname()),
                    "avatar",String.valueOf(user.getAvatar())
                    );
            stringRedisTemplate.opsForList().rightPush("article:commentList:"+articleId,String.valueOf(comment.getId()));
            stringRedisTemplate.expire("article:commentList:"+articleId, 1, TimeUnit.DAYS);
            stringRedisTemplate.opsForHash().putAll("article:comment:"+comment.getId(),commentMap);
            stringRedisTemplate.expire("article:comment:"+comment.getId(), 1, TimeUnit.DAYS);
            stringRedisTemplate.opsForHash().increment("article:"+articleId,"contentCount",1);
            stringRedisTemplate.delete("article:hotArticleList:");
        } finally {
            lock.unlock();
        }


    }

    @Override
    public List<CommentVO> getCommentList(Long articleId) {
        String keyCommentList = "article:commentList:" + articleId;
        List<String> commentIdList = stringRedisTemplate.opsForList().range(keyCommentList, 0, -1);

        if (CollUtil.isNotEmpty(commentIdList)) {
            // 缓存存在 → 批量查询Hash
            List<CommentVO> result = new ArrayList<>();
            for (String commentId : commentIdList) {
                String keyHash = "article:comment:" + commentId;
                Map<Object, Object> entries = stringRedisTemplate.opsForHash().entries(keyHash);
                if (MapUtil.isEmpty(entries)) continue;

                CommentVO vo = new CommentVO();
                BeanUtil.fillBeanWithMap(entries, vo, false);
                result.add(vo);
            }
            return result;
        }

        // 2. 缓存不存在 → 查询数据库
        LambdaQueryWrapper<Comment> queryWrapper = Wrappers.lambdaQuery();
        queryWrapper.eq(Comment::getArticleId, articleId)
                .orderByDesc(Comment::getCreateTime);
        List<Comment> comments = commentMapper.selectList(queryWrapper);

        if (CollUtil.isEmpty(comments)) {
            return Collections.emptyList();
        }

        // 3. 批量查询用户 → 解决N+1问题
        Set<Long> userIds = comments.stream()
                .map(Comment::getUserId)
                .collect(Collectors.toSet());

        LambdaQueryWrapper<User> userQuery = Wrappers.lambdaQuery();
        userQuery.in(User::getId, userIds);
        List<User> users = userMapper.selectList(userQuery);

        Map<Long, User> userMap = users.stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        // 4. 封装VO + 写入Redis
        List<CommentVO> result = new ArrayList<>();
        List<String> redisIdList = new ArrayList<>();

        for (Comment comment : comments) {
            CommentVO vo = new CommentVO();
            BeanUtil.copyProperties(comment, vo);

            // 用户信息（防空指针）
            User user = userMap.get(comment.getUserId());
            if (user != null) {
                vo.setUsername(user.getUsername());
                vo.setAvatar(user.getAvatar());
            }

            result.add(vo);
            redisIdList.add(String.valueOf(comment.getId()));

            // 5. 存入Redis Hash
            String keyHash = "article:comment:" + comment.getId();
            Map<String, String> map = Map.of(
                    "commentId", String.valueOf(vo.getCommentId()),
                    "userId", String.valueOf(vo.getUserId()),
                    "username", vo.getUsername(),
                    "content", vo.getContent(),
                    "createTime", String.valueOf(vo.getCreateTime()),
                    "likeCount", String.valueOf(vo.getLikeCount()),
                    "avatar", vo.getAvatar()
            );
            stringRedisTemplate.opsForHash().putAll(keyHash, map);
            stringRedisTemplate.expire(keyHash, 1, TimeUnit.DAYS);
        }


        if (CollUtil.isNotEmpty(redisIdList)) {
            stringRedisTemplate.opsForList().leftPushAll(keyCommentList, redisIdList);
            stringRedisTemplate.expire(keyCommentList, 1, TimeUnit.DAYS);
        }

        return result;
    }

    @Override
    public ArticleVO fresh(Long id) {
        Article article=new Article();
        ArticleVO articleVO=new ArticleVO();
        Map<Object, Object> entries = stringRedisTemplate.opsForHash().entries("article:" + id);
        if (!entries.isEmpty()){
            BeanUtil.fillBeanWithMap(entries,article,true);
            BeanUtil.copyProperties(article,articleVO);
            String avatar = stringRedisTemplate.opsForHash().get(("user:" + article.getUserId()), "avatar").toString();
            String nickname = stringRedisTemplate.opsForHash().get(("user:" + article.getUserId()), "nickname").toString();

            articleVO.setNickname(nickname);
            articleVO.setAvatar(avatar);
            Long likeCount = getLikeCount(id);
            articleVO.setLikeCount(likeCount);
            Long count = articleMapper.selectCount(
                    Wrappers.lambdaQuery(Article.class)
                            .eq(Article::getUserId, article.getUserId())
            );
            articleVO.setArticleNum(count);
            List<Article> articleList = articleMapper.selectList(
                    Wrappers.lambdaQuery(Article.class)
                            .eq(Article::getType, article.getType()).last("LIMIT 3")
            );
            articleVO.setRecommendedArticles(articleList);
            return articleVO;
        }

        article = articleMapper.selectById(id);
        articleVO=new ArticleVO();
        BeanUtils.copyProperties(article,articleVO);
        User user = userMapper.selectById(article.getUserId());
        articleVO.setNickname(user.getNickname());
        articleVO.setAvatar(user.getAvatar());
        Long likeCount = getLikeCount(id);
        articleVO.setLikeCount(likeCount);
        Long count = articleMapper.selectCount(
                Wrappers.lambdaQuery(Article.class)
                        .eq(Article::getUserId, article.getUserId())
        );
        articleVO.setArticleNum(count);
        List<Article> articleList = articleMapper.selectList(
                Wrappers.lambdaQuery(Article.class)
                        .eq(Article::getType, article.getType()).last("LIMIT 3")
        );
        articleVO.setRecommendedArticles(articleList);

        return articleVO;

    }

    @Override
    public SseEmitter getSummary(String content) {
        SseEmitter emitter = new SseEmitter(-1L);


        webClient.post()
                .uri("http://localhost:8000/article/summary")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("content", content))
                // 强制指定接收类型为 text/event-stream
                .accept(MediaType.TEXT_EVENT_STREAM)
                .retrieve()
                // 直接用 DataBuffer 接收，不做任何字符串转换，避免编码问题
                .bodyToFlux(DataBuffer.class)
                .doOnNext(dataBuffer -> {
                    try {
                        byte[] bytes = new byte[dataBuffer.readableByteCount()];
                        dataBuffer.read(bytes);
                        DataBufferUtils.release(dataBuffer);
                        // 直接发送原始字节，Spring 会按 Controller 上的 UTF-8 配置处理
                        emitter.send(bytes);
                    } catch (Exception e) {
                        emitter.completeWithError(e);
                    }
                })
                .doOnComplete(emitter::complete)
                .doOnError(emitter::completeWithError)
                .subscribe();

        return emitter;

    }

    @Override
    public List<ArticleVO> getHotContent() {
        Set<Object> keys = stringRedisTemplate.opsForHash().keys(HOT_ARTICLE_KEY + ":*");
        if (keys!=null&&!keys.isEmpty()){
            throw new RuntimeException("后台无数据");
        }
        Set<Long> ids = new HashSet<>();
        ScanOptions scanOptions = ScanOptions.scanOptions()
                .match(HOT_ARTICLE_KEY+":*")
                .count(100)
                .build();
        try (Cursor<String> cursor = redisTemplate.scan(scanOptions)) {
            while (cursor.hasNext()) {
                String key = cursor.next();

                Object idObj = redisTemplate.opsForHash().get(key, "id");
                if (idObj != null) {
                    ids.add(Long.parseLong(idObj.toString()));
                }
            }
            List<ArticleVO> list=new ArrayList<>();
            for (Long id : ids) {
                ArticleVO articleVO = new ArticleVO();
                Map<Object, Object> entries = stringRedisTemplate.opsForHash().entries(HOT_ARTICLE_KEY + "article:" + id);
                if (entries ==null){
                    throw new RuntimeException("后台无数据");
                }
                BeanUtil.fillBeanWithMap(entries,articleVO,false,false);
                list.add(articleVO);
            }
            return list;

        }


        
    }




    // 点赞/取消点赞
    public boolean like(Long articleId, Long userId) {
        String key = LIKE_KEY_PREFIX + articleId;
        Boolean isMember = redisTemplate.opsForSet().isMember(key, userId.toString());
        getArticle(articleId);
        if (Boolean.TRUE.equals(isMember)) {
            redisTemplate.opsForSet().remove(key, userId.toString());
            articleMapper.decrementLikeCount(articleId);
            stringRedisTemplate.opsForHash().increment("article:hotArticle:" + articleId,"like_count",-1);

            return false;
        } else {
            redisTemplate.opsForSet().add(key, userId.toString());
            articleMapper.incrementLikeCount(articleId);
            stringRedisTemplate.opsForHash().increment("article:hotArticle:" + articleId,"like_count",1);
            return true;
        }
    }

    // 获取文章点赞数
    public Long getLikeCount(Long articleId) {
        String key = LIKE_KEY_PREFIX + articleId;
        return redisTemplate.opsForSet().size(key);
    }

    @Override
    public List<LookArticleVO> getHotArticle() {
        Long currentUserId = BaseContext.getCurrentId();
        List<String> articleList = stringRedisTemplate.opsForList().range("article:hotArticleList:", 0, -1);
        if (!articleList.isEmpty()){
            List<LookArticleVO> HotList=new ArrayList<>();

            for (String articleId : articleList) {
                LookArticleVO lookArticleVO=new LookArticleVO();
                Map<Object, Object> hotMap = stringRedisTemplate.opsForHash().entries("article:hotArticle:" + articleId);
                BeanUtil.fillBeanWithMap(hotMap,lookArticleVO,true);
                Object contentCount = stringRedisTemplate.opsForHash().get("article:hotArticle:" + articleId, "contentCount");
                lookArticleVO.setCommentCount(Long.valueOf(contentCount.toString()));
                lookArticleVO.setIsLiked(isLikedBy(articleId, currentUserId));
                HotList.add(lookArticleVO);
            }
            return HotList;
        }


        stringRedisTemplate.delete("article:hotArticleList:");
        LambdaQueryWrapper<Article> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.orderByDesc(Article::getLikeCount).last("LIMIT 6");
        List<Article> articles = articleMapper.selectList(queryWrapper);
        if (articles==null||articles.isEmpty()){
            return new ArrayList<>();
            /*throw new RuntimeException("作品还未发布");*/
        }

        List<LookArticleVO> lookList=new ArrayList<>();
        Map<String,String> map=new HashMap<>();
        for (Article article : articles) {
            LookArticleVO l=new LookArticleVO();
            BeanUtils.copyProperties(article,l);
            Object avatar = stringRedisTemplate.opsForHash().get("user:" + article.getUserId(), "avatar");
            if (avatar!=null){
                l.setAvatar(avatar.toString());
            }
            stringRedisTemplate.opsForList().rightPush("article:hotArticleList:",String.valueOf(article.getId()));
            stringRedisTemplate.expire("article:hotArticleList:",12,TimeUnit.HOURS);
            map.put("id",String.valueOf(l.getId()));
            map.put("title",l.getTitle());
            map.put("like_count",String.valueOf(l.getLikeCount()));
            map.put("create_time",l.getCreateTime().toString());
            map.put("image",l.getImage());
            map.put("view_count",String.valueOf(l.getViewCount()));
            map.put("contentCount",String.valueOf(l.getCommentCount()));
            map.put("avatar",l.getAvatar());
            stringRedisTemplate.opsForHash().putAll("article:hotArticle:" + article.getId(),map);
            l.setIsLiked(isLikedBy(String.valueOf(article.getId()), currentUserId));
            lookList.add(l);
        }
        return lookList;
    }

    // 点赞状态不进 article:hotArticle 缓存——那是全站共享的，按用户存会互相覆盖
    private boolean isLikedBy(String articleId, Long userId) {
        if (userId == null) {
            return false;
        }
        return Boolean.TRUE.equals(
                redisTemplate.opsForSet().isMember(LIKE_KEY_PREFIX + articleId, userId.toString())
        );
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void createArticle(ArticleDTO articleDTO) {
        if (articleDTO == null) {
            throw new RuntimeException("不能为空");
        }

        Article article = new Article();
        BeanUtils.copyProperties(articleDTO, article);
        article.setCreateTime(LocalDateTime.now());
        article.setLikeCount(0);
        article.setUserId(BaseContext.getCurrentId());
        article.setViewCount(0);
        article.setCommentCount(0L);

        // 插入数据库，ID 自动回填
        articleMapper.insert(article);

        // 全部用 String，不许用 Object！！！
        Map<String, String> map = new HashMap<>();
        map.put("title", article.getTitle());
        map.put("view_count", String.valueOf(article.getViewCount()));
        map.put("like_count", String.valueOf(article.getLikeCount()));
        map.put("create_time", article.getCreateTime().toString());
        map.put("contentCount", String.valueOf(article.getCommentCount()));
        map.put("id", String.valueOf(article.getId()));
        map.put("content", article.getContent());
        map.put("user_id", String.valueOf(article.getUserId()));
        map.put("image", article.getImage() == null ? "" : article.getImage());
        map.put("type", article.getType() == null ? "" : article.getType());


        HashMap<String,String> hotMap=new HashMap<>();
        LookArticleVO l=new LookArticleVO();
        BeanUtils.copyProperties(article,l);
        Object avatar = stringRedisTemplate.opsForHash().get("user:" + article.getUserId(), "avatar");
        if (avatar!=null){
            l.setAvatar(avatar.toString());
        }
        stringRedisTemplate.opsForList().rightPush("article:hotArticleList:",String.valueOf(article.getId()));
        stringRedisTemplate.expire("article:hotArticleList:",12,TimeUnit.HOURS);
        hotMap.put("id",String.valueOf(l.getId()));
        hotMap.put("title",l.getTitle());
        hotMap.put("like_count",String.valueOf(l.getLikeCount()));
        hotMap.put("create_time",l.getCreateTime().toString());
        hotMap.put("image",l.getImage());
        hotMap.put("view_count",String.valueOf(l.getViewCount()));
        hotMap.put("contentCount",String.valueOf(l.getCommentCount()));
        hotMap.put("avatar",l.getAvatar());
        stringRedisTemplate.opsForHash().putAll("article:hotArticle:" + article.getId(),hotMap);
        // 存入 Redis
        stringRedisTemplate.opsForHash().putAll("article:" + article.getId(), map);
    }

    @Override
    public ArticleVO getArticle(Long id) {
        Article article=new Article();
        ArticleVO articleVO=new ArticleVO();
        Map<Object, Object> entries = stringRedisTemplate.opsForHash().entries("article:" + id);
        if (!entries.isEmpty()){
            BeanUtil.fillBeanWithMap(entries,article,true);
            BeanUtil.copyProperties(article,articleVO);
            String avatar = stringRedisTemplate.opsForHash().get(("user:" + article.getUserId()), "avatar").toString();
            String nickname = stringRedisTemplate.opsForHash().get(("user:" + article.getUserId()), "nickname").toString();
            String viewCountStr = (String) stringRedisTemplate.opsForHash().get("article:" + id, "view_count");
            int realViewCount = viewCountStr != null ? Integer.parseInt(viewCountStr) : 0;

            // 3. 构建一个只带 id 和 viewCount 的对象，发 MQ 同步数据库
            Article syncArticle = new Article();
            syncArticle.setId(id);
            syncArticle.setViewCount(realViewCount);
            rabbitTemplate.convertAndSend("async.save.db.queue", syncArticle);





            articleVO.setNickname(nickname);
            articleVO.setAvatar(avatar);
            Long likeCount = getLikeCount(id);
            articleVO.setLikeCount(likeCount);
            Long count = articleMapper.selectCount(
                    Wrappers.lambdaQuery(Article.class)
                            .eq(Article::getUserId, article.getUserId())
            );
            articleVO.setArticleNum(count);
            List<Article> articleList = articleMapper.selectList(
                    Wrappers.lambdaQuery(Article.class)
                            .eq(Article::getType, article.getType()).last("LIMIT 3")
            );
            articleVO.setRecommendedArticles(articleList);
            stringRedisTemplate.opsForHash().increment("article:hotArticle:" +id,"view_count",1);
            stringRedisTemplate.opsForHash().increment("article:" +id,"view_count",1);
            return articleVO;
        }
        article = getView(id);
        articleVO=new ArticleVO();
        BeanUtils.copyProperties(article,articleVO);
        User user = userMapper.selectById(article.getUserId());
        articleVO.setNickname(user.getNickname());
        articleVO.setAvatar(user.getAvatar());
        Long likeCount = getLikeCount(id);
        articleVO.setLikeCount(likeCount);
        Long count = articleMapper.selectCount(
                Wrappers.lambdaQuery(Article.class)
                        .eq(Article::getUserId, article.getUserId())
        );
        articleVO.setArticleNum(count);
        List<Article> articleList = articleMapper.selectList(
                Wrappers.lambdaQuery(Article.class)
                        .eq(Article::getType, article.getType()).last("LIMIT 3")
        );
        articleVO.setRecommendedArticles(articleList);

        return articleVO;
    }

    public Article getView(Long articleId){
        List resultList = null;
        try {
            resultList = incrementViewCount(articleId);
        } catch (Exception e) {
            log.error("Redis 数据获取失败", e);
            Article article = articleMapper.selectById(articleId);
            return article;

        }
            if (resultList.size()<2){
                throw new RuntimeException("获取文章数据异常");
            }
        Long views  =(Long) resultList.get(0);
        List<Object> articleList=(List<Object>) resultList.get(1);
        Map<String, String> articleMap = new HashMap<>();
        for (int i = 0; i < articleList.size(); i += 2) {
            String key = (String) articleList.get(i);
            String value = (String) articleList.get(i + 1);
            articleMap.put(key, value);
        }
        Article article=new Article();
        BeanUtil.fillBeanWithMapIgnoreCase(articleMap, article, true);
        article.setViewCount(views.intValue());
        LocalDateTime date=article.getCreateTime();
        article.setCreateTime(null);
        stringRedisTemplate.opsForHash().increment("article:hotArticle:" + articleId,"view_count",1);
        rabbitTemplate.convertAndSend("async.save.db.queue",article);
        article.setCreateTime(date);
        return article;
    }

}