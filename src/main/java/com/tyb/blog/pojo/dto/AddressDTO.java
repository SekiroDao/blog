package com.tyb.blog.pojo.dto;

import lombok.Data;

@Data
public class AddressDTO {
    // 前端把「省+市+区+详细地址」拼好的整串，user_address 表就这一列
    private String address;
}
