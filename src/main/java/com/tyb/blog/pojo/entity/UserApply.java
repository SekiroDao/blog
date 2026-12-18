package com.tyb.blog.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
@TableName("user_apply")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserApply {
    private String applyType;
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long applyUserId;
    private Long targetUserId;
    private String applyRemark;
    //0=待处理 1=同意 2=拒绝
    private short applyStatus;
    private LocalDateTime createTime;
    private String applyUserNickname;
}
