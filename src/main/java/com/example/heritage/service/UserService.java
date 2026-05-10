package com.example.heritage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.heritage.common.Result;
import com.example.heritage.dto.command.*;
import com.example.heritage.dto.response.UserDetailResponseDTO;
import com.example.heritage.dto.response.UserLoginResponseDTO;
import com.example.heritage.entity.User;
import com.example.heritage.enums.UserType;
import com.example.heritage.exception.BusinessException;
import com.example.heritage.exception.ServiceException;
import com.example.heritage.mapper.UserMapper;
import com.example.heritage.service.convert.UserConvert;
import com.example.heritage.util.JwtTokenUtils;
import jakarta.annotation.Resource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class UserService {
    @Resource
    UserMapper userMapper;
    BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(12);

    public UserDetailResponseDTO register(UserRegisterCommandDTO registerDTO) {
        //校验信息
        /**
         * 1.两次密码不一致
         * 2.用户名已存在
         * 3.邮箱被注册了
         * 4.无效的用户类型
         */
        try {
            if (!registerDTO.getPassword().equals(registerDTO.getConfirmPassword())) {
                throw new BusinessException("两次密码不一致");
            }
            QueryWrapper<User> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("username", registerDTO.getUsername());

            int count = userMapper.selectCount(queryWrapper).intValue();
            if (count > 0) {
                throw new BusinessException("用户名已经存在");

            }
            QueryWrapper<User> queryWrapper2 = new QueryWrapper<>();
            queryWrapper2.eq("email", registerDTO.getUsername());
            int count2 = userMapper.selectCount(queryWrapper2).intValue();
            if (count2 > 0) {
                throw new BusinessException("邮箱已经存在");

            }
            //类型校验
            if (!UserType.isValidCode(registerDTO.getUserType())) {
                throw new BusinessException("无效用户类型");
            }

            //我们只有dto 无user对象
            String encodePassword = passwordEncoder.encode(registerDTO.getPassword());
            User user = UserConvert.registerCommandToEntity(registerDTO, encodePassword);

            userMapper.insert(user);
            UserDetailResponseDTO responseDTO = UserConvert.entryToDetailResponse(user);
            return responseDTO;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("注册失败，请重试");
        }

    }
//
    public UserDetailResponseDTO getUserById(Long userid) {
        User user = userMapper.selectById(userid);
        UserDetailResponseDTO responseDTO = UserConvert.entryToDetailResponse(user);
        return responseDTO;
    }
//登录
    public UserLoginResponseDTO login(UserLoginCommandDTO userLoginCommandDTO) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getUsername, userLoginCommandDTO.getUsername())
                .or()
                .eq(User::getEmail, userLoginCommandDTO.getUsername());

        User user = userMapper.selectOne(queryWrapper);
        if (user == null) {
            throw new BusinessException("用户不存在");

        }
        if (!passwordEncoder.matches(userLoginCommandDTO.getPassword(), user.getPassword())) {
            throw new BusinessException("用户名或者密码错误");
        }
        if (!user.isActive()) {
            throw new BusinessException("用户已禁用,请联系管理员");
        }
        String token = JwtTokenUtils.generateToken(user.getId(), user.getUsername(), user.getUserType());

        return UserConvert.buildLoginResponse(user, token);

    }

//重置密码
    public void resetPassword(UserResetPasswordCommandDTO userResetPasswordCommandDTO) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getUsername, userResetPasswordCommandDTO.getUsername());
        User user = userMapper.selectOne(queryWrapper);
        try {
            if (user == null) {
                throw new BusinessException("用户不存在");

            }
            if (!user.getEmail().equals(userResetPasswordCommandDTO.getEmail())) {
                throw new BusinessException("邮箱和用户名不匹配");
            }
            if (!user.getPhone().equals(userResetPasswordCommandDTO.getPhone())) {
                throw new BusinessException("手机号和用户名不匹配");
            }
            //重置密码
            user.setPassword(passwordEncoder.encode(userResetPasswordCommandDTO.getNewPassword()));
            user.setUpdatedAt(LocalDateTime.now());
            userMapper.updateById(user);
        } catch (BusinessException e) {
            throw e;

        } catch (Exception e) {
            e.printStackTrace();
            throw new ServiceException("密码重置失败，请稍后在试");
        }
    }

    public Result<UserDetailResponseDTO> getCurrentUser() {
        try{
            UserDetailResponseDTO currentUser = JwtTokenUtils.getCurrentUser();
            if (currentUser==null)
            {return Result.error("未登录或者token已过期");
            }
            return  Result.success(currentUser);
            }catch (Exception e){
            return  Result.error("获取用户失败");
        }
    }

    public UserDetailResponseDTO updateUser(Long id, UserUpdateCommandDTO userUpdateCommandDTO) {
       try {
           User user = userMapper.selectById(id);
           if (user == null) {
               throw new BusinessException("该用户不存在");

           }
           if (userUpdateCommandDTO.getEmail() != null && !userUpdateCommandDTO.getEmail().equals(user.getEmail())) {
               QueryWrapper<User> queryWrapper = new QueryWrapper<>();
               queryWrapper.ne("id", user.getId());
               queryWrapper.eq("email", userUpdateCommandDTO.getEmail());
               int i = userMapper.selectCount(queryWrapper).intValue();
               if (i > 0) {
                   throw new BusinessException("邮箱已经被其他人使用");
               }

           }
           if (userUpdateCommandDTO.getUserType() != null && !UserType.isValidCode(userUpdateCommandDTO.getUserType())) {
               throw new BusinessException("无效的用户类型");
           }
           //将页面传递过来的数据放入到user
           UserConvert.applyUpdateToEntity(user, userUpdateCommandDTO);
           userMapper.updateById(user);
           return UserConvert.entryToDetailResponse(user);
       }    catch (BusinessException e){
           throw e;
       }    catch (Exception e){
           throw  new ServiceException("更新用户信息失败");
       }
    }

    public UserDetailResponseDTO updatePassword(Long id, UserPasswordUpdateCommandDTO userPasswordUpdateCommandDTO) {
        try {
            User user = userMapper.selectById(id);
            if (user == null) {
                throw new BusinessException("该用户不存在");

            }

            //将页面传递过来的数据放入到user
//            UserConvert.applyUpdateToEntity(user, userPasswordUpdateCommandDTO);
            if (!passwordEncoder.matches(userPasswordUpdateCommandDTO.getOldPassword(),user.getPassword())
            )
            {
                throw new BusinessException("旧密码不正确");
            }
            String newEncodePassword = passwordEncoder.encode(userPasswordUpdateCommandDTO.getNewPassword());
            user.setPassword(newEncodePassword);
            user.setUpdatedAt(LocalDateTime.now());
            userMapper.updateById(user);
            return UserConvert.entryToDetailResponse(user);
        }    catch (BusinessException e){
            throw e;
        }    catch (Exception e){
            throw  new ServiceException("更新用户信息失败");
        }

    }
    
    /**
     * 获取总用户数
     */
    public long getTotalUserCount() {
        return userMapper.selectCount(null);
    }
    
    /**
     * 获取今日新用户数
     */
    public long getTodayNewUserCount() {
        LocalDateTime today = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0).withNano(0);
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.ge(User::getCreatedAt, today);
        return userMapper.selectCount(queryWrapper);
    }
    
    /**
     * 获取近7天新增用户数
     */
    public int[] getLast7DaysNewUserCount() {
        int[] counts = new int[7];
        LocalDateTime now = LocalDateTime.now();
        
        for (int i = 6; i >= 0; i--) {
            LocalDateTime start = now.minusDays(i).withHour(0).withMinute(0).withSecond(0).withNano(0);
            LocalDateTime end = start.plusDays(1);
            
            LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.ge(User::getCreatedAt, start).lt(User::getCreatedAt, end);
            counts[6 - i] = userMapper.selectCount(queryWrapper).intValue();
        }
        
        return counts;
    }
}
