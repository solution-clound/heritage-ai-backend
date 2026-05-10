package com.example.heritage.service.convert;

import com.example.heritage.dto.command.ActivitySignupCreateCommandDTO;
import com.example.heritage.dto.response.ActivitySignupResponseDTO;
import com.example.heritage.entity.ActivitySignup;

public class ActivitySignupConvert {
    public static ActivitySignup createCommandToEntity(ActivitySignupCreateCommandDTO createDTO) {
        return ActivitySignup.builder()
                .activityId(createDTO.getActivityId())
                .userId(createDTO.getUserId())
                .status(0) // 默认待审状态
                // createTime 由 MyBatis-Plus 自动填充
                .build();
    }

    public static ActivitySignupResponseDTO entityToResponse(ActivitySignup signup) {
        ActivitySignupResponseDTO response = new ActivitySignupResponseDTO();
        response.setId(signup.getId());
        response.setActivityId(signup.getActivityId());
        response.setUserId(signup.getUserId());
        response.setStatus(signup.getStatus());
        response.setStatusName(signup.getStatusDisplayName());
        response.setCreateTime(signup.getCreateTime());

        return response;
    }
    }

