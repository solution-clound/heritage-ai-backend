package com.example.heritage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.heritage.entity.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {

}
