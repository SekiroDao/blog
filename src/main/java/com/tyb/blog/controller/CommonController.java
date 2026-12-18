package com.tyb.blog.controller;


import com.tyb.blog.result.Result;
import com.tyb.blog.tools.AliOssUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/common")
@Slf4j
public class CommonController {
    @Autowired
    private AliOssUtil aliOssUtil;

    @PostMapping("/upload")
    public Result<String> upload(MultipartFile file){
        String originalFilename = file.getOriginalFilename();

        log.info("文件上传");
        String filePath = null;
        try {
            String extension=originalFilename.substring(originalFilename.lastIndexOf("."));
            String objectName=UUID.randomUUID().toString()+extension;
            filePath = aliOssUtil.upload(file.getBytes(), objectName);
        } catch (Exception e) {
            return Result.fail("文件上传失败");
        }
        return Result.success(filePath);
    }
}
