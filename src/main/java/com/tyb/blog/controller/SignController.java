package com.tyb.blog.controller;

import com.tyb.blog.result.Result;
import com.tyb.blog.service.SignService;
import com.tyb.blog.tools.BaseContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;


@RestController
@RequestMapping("/sign")
public class SignController {

    @Autowired
    private SignService signService;

    /**
     * 用户今日签到
     */
    @PostMapping("/do")
    public Result<Integer> sign() {
        int days = signService.userSign(BaseContext.getCurrentId());
        return Result.success(days);
    }

    /**
     * 获取连续签到天数
     */
    @GetMapping("/continuous")
    public Result<Integer> getContinuousDays() {
        int days = signService.getContinuousSignDays(BaseContext.getCurrentId());
        return Result.success(days);
    }
    @GetMapping("/select")
    public Result<List> getSignList(){
        List<Integer> list = signService.getCurrentMonthSignData();
        return Result.success(list);
    }
}