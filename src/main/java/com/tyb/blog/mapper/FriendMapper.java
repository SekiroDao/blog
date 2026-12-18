package com.tyb.blog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tyb.blog.pojo.entity.User;
import com.tyb.blog.pojo.entity.UserApply;
import com.tyb.blog.pojo.entity.UserFriend;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface FriendMapper extends BaseMapper<UserApply> {

    @Insert("insert into user_friend(user_id,friend_id,friend_nickname,friend_avatar,create_time)values (#{userId},#{friendId},#{friendNickname},#{friendAvatar},#{createTime})")
    void insertUserFriend(UserFriend userFriend);

    @Select("select count(*) from user_friend where user_id=#{userId}")
    Long getCount(Long userId);

    @Select("select * from sys_user where id in (select friend_id from user_friend where user_id=#{userId})")
    List<User> getUsers(Long userId);

    @Select("select friend_id from user_friend where user_id=#{userId}")
    List<Long> getFriendId(Long userId);
}
