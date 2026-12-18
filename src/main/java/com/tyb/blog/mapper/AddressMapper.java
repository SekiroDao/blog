package com.tyb.blog.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AddressMapper {
    @Select("select address from user_address where user_id=#{userId}")
    String getAddress(Long userId);

    // user_id 是主键，每个用户最多一行；没有就插入、已有就覆盖
    @Insert("insert into user_address(user_id, address) values(#{userId}, #{address}) "
            + "on duplicate key update address = values(address)")
    void upsertAddress(@Param("userId") Long userId, @Param("address") String address);
}
