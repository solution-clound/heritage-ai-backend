package com.example.heritage.service.convert;

import com.example.heritage.dto.command.UserRegisterCommandDTO;
import com.example.heritage.dto.command.UserUpdateCommandDTO;
import com.example.heritage.dto.response.UserDetailResponseDTO;
import com.example.heritage.dto.response.UserLoginResponseDTO;
import com.example.heritage.entity.User;
import com.example.heritage.enums.UserStatus;

import java.time.LocalDateTime;

public class UserConvert {

    public static User registerCommandToEntity(UserRegisterCommandDTO registerDTO, String encodePassword) {
        return User.builder()
                .username(registerDTO.getUsername())
                .email(registerDTO.getEmail())
                .password(encodePassword)
                .name(registerDTO.getName())
                .phone(registerDTO.getPhone())
                .sex(registerDTO.getSex())
                .userType(registerDTO.getUserType())
                .status(UserStatus.NORMAL.getCode()) // 默认正常状态
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }


    public static UserDetailResponseDTO entryToDetailResponse(User user) {
        return UserDetailResponseDTO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .name(user.getName())
                .avatar(user.getAvatar())
                .phone(user.getPhone())
                .sex(user.getSex())
                .userType(user.getUserType())
                .userTypeDisplayName(user.getUserTypeDisplayName())
                .status(user.getStatus())
                .statusDisplayName(user.getStatusDisplayName())
                .displayName(user.getDisplayName())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }

    public static UserLoginResponseDTO buildLoginResponse(User user, String token) {
        UserDetailResponseDTO userInfo = entryToDetailResponse(user);
        return UserLoginResponseDTO.builder()
                .userInfo(userInfo)
                .token(token)
                .roleType(userInfo.getUserType())
                .build();

    }

    public static void applyUpdateToEntity(User user, UserUpdateCommandDTO userUpdateCommandDTO) {
        if (userUpdateCommandDTO.getEmail() != null) {
            user.setEmail(userUpdateCommandDTO.getEmail());
        }
        if (userUpdateCommandDTO.getName() != null) {
            user.setName(userUpdateCommandDTO.getName());
        }
        if (userUpdateCommandDTO.getAvatar() != null) {
            user.setAvatar(userUpdateCommandDTO.getAvatar());
        }
        if (userUpdateCommandDTO.getPhone() != null) {
            user.setPhone(userUpdateCommandDTO.getPhone());
        }
        if (userUpdateCommandDTO.getSex() != null) {
            user.setSex(userUpdateCommandDTO.getSex());
        }
        if (userUpdateCommandDTO.getUserType() != null) {
            user.setUserType(userUpdateCommandDTO.getUserType());
        }
        if (userUpdateCommandDTO.getStatus() != null) {
            user.setStatus(userUpdateCommandDTO.getStatus());
        }
        user.setUpdatedAt(LocalDateTime.now());
    }
}
