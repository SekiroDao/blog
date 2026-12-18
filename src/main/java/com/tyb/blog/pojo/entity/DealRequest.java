package com.tyb.blog.pojo.entity;

import lombok.Data;

@Data
public class DealRequest {
    private Long applyId;
    private Long targetUserId;
    private short applyStatus;
}