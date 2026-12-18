package com.tyb.blog.controller;

import com.tyb.blog.exception.BusinessException;
import com.tyb.blog.mapper.AddressMapper;
import com.tyb.blog.pojo.dto.AddressDTO;
import com.tyb.blog.result.Result;
import com.tyb.blog.tools.BaseContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/address")
@Slf4j
public class AddressController {

    // user_address.address 是 varchar(255)，超长会让 MySQL 抛错变成 500
    private static final int MAX_ADDRESS_LENGTH = 255;

    @Autowired
    private AddressMapper addressMapper;

    @GetMapping
    public Result<String> getAddress() {
        Long userId = BaseContext.getCurrentId();
        return Result.success(addressMapper.getAddress(userId));
    }

    @PutMapping
    public Result<String> updateAddress(@RequestBody AddressDTO addressDTO) {
        Long userId = BaseContext.getCurrentId();
        String address = addressDTO.getAddress();
        if (address == null || address.isBlank()) {
            throw new BusinessException(400, "地址不能为空");
        }
        address = address.trim();
        if (address.length() > MAX_ADDRESS_LENGTH) {
            throw new BusinessException(400, "地址不能超过 " + MAX_ADDRESS_LENGTH + " 个字符");
        }

        addressMapper.upsertAddress(userId, address);
        log.info("用户 {} 更新地址: {}", userId, address);
        return Result.success(address);
    }
}
