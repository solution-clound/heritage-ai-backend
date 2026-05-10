package com.example.heritage.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.common.Result;
import com.example.heritage.dto.command.*;
import com.example.heritage.dto.response.UserDetailResponseDTO;
import com.example.heritage.dto.response.UserLoginResponseDTO;
import com.example.heritage.dto.response.UserPageResponseDTO;
import com.example.heritage.entity.User;
import com.example.heritage.exception.BusinessException;
import com.example.heritage.mapper.UserMapper;
import com.example.heritage.service.UserService;
import com.example.heritage.util.JwtTokenUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@Slf4j
@RequestMapping("/user")
public class UserController {

    @Autowired
    UserService userService;

    @Autowired
    UserMapper userMapper;
    @RequestMapping("/add")
    public Result<UserDetailResponseDTO> register(@RequestBody UserRegisterCommandDTO userRegisterCommandDTO){
        System.out.println(userRegisterCommandDTO);
        UserDetailResponseDTO response = userService.register(userRegisterCommandDTO);
        return Result.success("注册成功",response);
    }

    @RequestMapping("/login")
    public Result<UserLoginResponseDTO> login(@RequestBody UserLoginCommandDTO loginDTO ){
        log.info("用户登录请求: {}", loginDTO.getUsername());
        UserLoginResponseDTO response = userService.login(loginDTO);
        return Result.success("登录成功",response);
    }

    @RequestMapping("/forget")
    public Result<Void> forget(@RequestBody UserResetPasswordCommandDTO userResetPasswordCommandDTO){
        userService.resetPassword(userResetPasswordCommandDTO);
        return Result.success();
    }
    @RequestMapping("/current")
    public Result<UserDetailResponseDTO> current(){
       Result<UserDetailResponseDTO> result=userService.getCurrentUser();
        return result;
    }
    //修改用户信息
    @RequestMapping("/{id}")
    public Result<UserDetailResponseDTO> updateUser(@PathVariable Long id, @RequestBody UserUpdateCommandDTO userUpdateCommandDTO){

       try{
           UserDetailResponseDTO currentUser = JwtTokenUtils.getCurrentUser();
            if (currentUser==null){
                throw new BusinessException("未登录或者过期了");
            }
            if (!currentUser.getId().equals(id)&&!currentUser.getUserType().equals("ADMIN"))
            {
                throw new BusinessException("无权限修改他人的基本信息");
            }
            UserDetailResponseDTO responseDTO= userService.updateUser(id,userUpdateCommandDTO);
            return  Result.success("更新成功",responseDTO);
       }catch (Exception e){}
       return Result.error("更新失败");
    }

    @RequestMapping("/password/{id}")
    public Result<Void> resetPassword(@PathVariable Long id, @RequestBody UserPasswordUpdateCommandDTO userPasswordUpdateCommandDTO){
        try{
            UserDetailResponseDTO currentUser = JwtTokenUtils.getCurrentUser();
            if (currentUser==null){
                throw new BusinessException("未登录或者过期了");
            }
            if (!currentUser.getId().equals(id)&&!currentUser.getUserType().equals("ADMIN"))
            {
                throw new BusinessException("无权限修改他人的基本信息");
            }
            UserDetailResponseDTO responseDTO= userService.updatePassword(id,userPasswordUpdateCommandDTO);
            return  Result.success();
        }catch (Exception e) {
        return Result.error("修改密码失败"+e.getMessage());
        }
        }

    /**
     * 分页查询用户列表
     */
    @GetMapping("/page")
    public Result<IPage<UserPageResponseDTO>> getUserPage(
            @RequestParam(defaultValue = "1") Integer currentPage,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String status) {
        try {
            Page<User> page = new Page<>(currentPage, size);
            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>();
            if (username != null && !username.isEmpty()) {
                wrapper.like(User::getUsername, username);
            }
            if (email != null && !email.isEmpty()) {
                wrapper.eq(User::getEmail, email);
            }
            wrapper.orderByDesc(User::getCreatedAt);
            IPage<User> userPage = userMapper.selectPage(page, wrapper);

            // 转换为DTO（排除密码）
            IPage<UserPageResponseDTO> result = userPage.convert(user -> {
                UserPageResponseDTO dto = new UserPageResponseDTO();
                BeanUtils.copyProperties(user, dto);
                // 脱敏手机号
                if (dto.getPhone() != null && dto.getPhone().length() > 7) {
                    dto.setPhone(dto.getPhone().substring(0, 3) + "****" + dto.getPhone().substring(dto.getPhone().length() - 4));
                }
                // 昵称（就是name）
                dto.setNickname(user.getName());
                // 用户类型文字
                String userTypeText = "普通用户";
                if ("ADMIN".equals(user.getUserType())) userTypeText = "管理员";
                dto.setUserTypeText(userTypeText);
                // 状态文字
                String statusText = "未知";
                if (user.getStatus() != null) {
                    if (user.getStatus() == 1) statusText = "正常";
                    else if (user.getStatus() == 0) statusText = "禁用";
                }
                dto.setStatusText(statusText);
                return dto;
            });

            return Result.success(result);
        } catch (Exception e) {
            log.error("分页查询用户失败", e);
            return Result.error("查询失败：" + e.getMessage());
        }
    }
}

