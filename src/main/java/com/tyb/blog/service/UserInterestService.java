package com.tyb.blog.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.tyb.blog.pojo.entity.UserInterest;


import java.io.IOException;

public interface UserInterestService extends IService<UserInterest> {
    /**
     * 全量同步user_interest到ES
     */
    void importAllToEs() throws IOException;
}
