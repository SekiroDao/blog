package com.tyb.blog.service;

import java.util.List;

public interface SignService {
    Integer userSign(Long userId);
    Integer getContinuousSignDays(Long userId);
    List<Integer> getCurrentMonthSignData();
}
