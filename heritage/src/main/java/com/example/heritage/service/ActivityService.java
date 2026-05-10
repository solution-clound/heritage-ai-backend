package com.example.heritage.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.dto.response.ActivityDetailResponseDTO;
import com.example.heritage.dto.response.ActivityResponseDTO;
import com.example.heritage.entity.Activity;
import com.example.heritage.entity.ActivitySignup;
import com.example.heritage.entity.SysFileInfo;
import com.example.heritage.exception.BusinessException;
import com.example.heritage.mapper.ActivityMapper;
import com.example.heritage.mapper.ActivitySignupMapper;
import com.example.heritage.mapper.SysFileInfoMapper;
import com.example.heritage.mapper.UserMapper;
import com.example.heritage.service.convert.ActivityConvert;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service

public class ActivityService {
    @Autowired
    ActivityMapper activityMapper;
    @Autowired
    SysFileInfoMapper sysFileInfoMapper;
    @Autowired
    UserMapper userMapper;
    @Autowired
    ActivitySignupMapper activitySignupMapper;
    public Page<ActivityResponseDTO> getActivityPage(Long current, Long size,String title ,String type, Integer status) {
        LambdaQueryWrapper<Activity> wrapper = new LambdaQueryWrapper<>();

        if (StrUtil.isNotBlank(title)) {
            wrapper.like(Activity::getTitle, title);
        }
        if (StrUtil.isNotBlank(type)) {
            wrapper.eq(Activity::getType, type);
        }
        if (status != null) {
            wrapper.eq(Activity::getStatus, status);
        }
        // 按创建时间倒序
        wrapper.orderByDesc(Activity::getCreateTime);
        Page<Activity> page=new Page<>(current,size);
        Page<Activity> activityPage= activityMapper.selectPage(page,wrapper);

        List<ActivityResponseDTO> responseDTOList = activityPage.getRecords().stream()
                .map(activity -> {
                    ActivityResponseDTO dto = ActivityConvert.entityToResponse(activity);
                    if (activity.getCreateTime() != null) {
                        SysFileInfo coverFile = sysFileInfoMapper.selectById(activity.getCoverFileId());
                        if (coverFile != null && coverFile.getStatus() != null && coverFile.getStatus() == 1) {
                            dto.setCoverFilePath(coverFile.getFilePath());
                        }
                    }
                    return dto;
                }).collect(Collectors.toList());
        Page<ActivityResponseDTO> responsePage = new Page<>(activityPage.getCurrent(), activityPage.getSize(), activityPage.getTotal());
            responsePage.setRecords(responseDTOList);
            return responsePage;
    }

    public ActivityDetailResponseDTO getActivityById(String activityId) {
        Activity activity= activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException("活动不存在");
        }
        ActivityDetailResponseDTO response=ActivityConvert.entityToDetailResponse(activity);

        //查找封面文件
        if (activity.getCoverFileId()!=null)
        {
            SysFileInfo coverFile= sysFileInfoMapper.selectById(activity.getCoverFileId());
            if(coverFile!=null&&coverFile.getStatus()!=null&&coverFile.getStatus()==1)
            {
                response.setCoverFilePath(coverFile.getFilePath());
            }
        }
        LambdaQueryWrapper<ActivitySignup> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ActivitySignup::getActivityId,activityId);
        Long signCount=activitySignupMapper.selectCount(queryWrapper);
        response.setSignupCount(signCount);
        return response;
    }
    
    /**
     * 获取总活动数
     */
    public long getTotalCount() {
        return activityMapper.selectCount(null);
    }

    /**
     * 获取正在进行中的活动
     *
     * @return 正在进行的活动列表
     */
    public List<ActivityResponseDTO> getOngoingActivities() {
        LambdaQueryWrapper<Activity> wrapper = new LambdaQueryWrapper<>();
        // status = 1 表示进行中
        wrapper.eq(Activity::getStatus, 1)
                .orderByAsc(Activity::getStartTime);

        List<Activity> activities = activityMapper.selectList(wrapper);

        return activities.stream()
                .map(activity -> {
                    ActivityResponseDTO dto = ActivityConvert.entityToResponse(activity);
                    if (activity.getCoverFileId() != null) {
                        SysFileInfo coverFile = sysFileInfoMapper.selectById(activity.getCoverFileId());
                        if (coverFile != null && coverFile.getStatus() != null && coverFile.getStatus() == 1) {
                            dto.setCoverFilePath(coverFile.getFilePath());
                        }
                    }
                    return dto;
                })
                .collect(Collectors.toList());
    }
}
