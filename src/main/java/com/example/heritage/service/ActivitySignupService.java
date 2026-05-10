package com.example.heritage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.heritage.dto.command.ActivitySignupCreateCommandDTO;
import com.example.heritage.dto.response.ActivitySignupResponseDTO;
import com.example.heritage.entity.Activity;
import com.example.heritage.entity.ActivitySignup;
import com.example.heritage.entity.User;
import com.example.heritage.exception.BusinessException;
import com.example.heritage.mapper.ActivityMapper;
import com.example.heritage.mapper.ActivitySignupMapper;
import com.example.heritage.mapper.UserMapper;
import com.example.heritage.service.convert.ActivitySignupConvert;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

@Service
public class ActivitySignupService {
    @Resource
    private ActivitySignupMapper activitySignupMapper;

    @Resource
    private ActivityMapper activityMapper;

    @Resource
    private UserMapper userMapper;

    public ActivitySignupResponseDTO createSignup(ActivitySignupCreateCommandDTO createDTO) {
        Activity activity=activityMapper.selectById(createDTO.getActivityId());
        if (activity==null){
            throw new BusinessException("活动不存在");
        }
        if(!activity.canSignup()){
            String activityStatusName = activity.getStatusDisplayName();
            if (activity.isDraft()) {
                throw new BusinessException("活动还在筹备中(状态: " + activityStatusName + ")，暂时不接受报名");
            } else if (activity.isInProgress()) {
                throw new BusinessException("活动已经开始(状态: " + activityStatusName + ")，报名时间已过");
            } else if (activity.isFinished()) {
                throw new BusinessException("活动已经结束(状态: " + activityStatusName + ")，无法报名");
            } else {
                throw new BusinessException("活动当前状态(" + activityStatusName + ")不接受报名，只有报名中的活动才能报名");
            }
        }
        User user=userMapper.selectById(createDTO.getUserId());
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        LambdaQueryWrapper<ActivitySignup> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ActivitySignup::getActivityId,createDTO.getActivityId())
                    .eq(ActivitySignup::getUserId,createDTO.getUserId());
            ActivitySignup existingSignup=activitySignupMapper.selectOne(queryWrapper);
        if (existingSignup != null) {
            throw new BusinessException("您已经报名该活动");
        }
        ActivitySignup signup= ActivitySignupConvert.createCommandToEntity(createDTO);
        activitySignupMapper.insert(signup);
        return getSignupById(signup.getId());

    }

    private ActivitySignupResponseDTO getSignupById(Long id) {
        ActivitySignup signup = activitySignupMapper.selectById(id);
        if (signup == null) {
            throw new BusinessException("报名记录不存在");
        }
        ActivitySignupResponseDTO response = ActivitySignupConvert.entityToResponse(signup);

        // 查询活动标题
        Activity activity = activityMapper.selectById(signup.getActivityId());
        if (activity != null) {
            response.setActivityTitle(activity.getTitle());
        }

        // 查询用户名
        User user = userMapper.selectById(signup.getUserId());
        if (user != null) {
            response.setUsername(user.getUsername());
        }
        return response;
    }
}
