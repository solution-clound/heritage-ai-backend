package com.example.heritage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.heritage.entity.UserPreference;
import com.example.heritage.mapper.UserPreferenceMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserPreferenceService {

    private final UserPreferenceMapper preferenceMapper;

    /**
     * 获取用户偏好
     */
    public UserPreference getPreference(Long userId) {
        return preferenceMapper.selectOne(
                new LambdaQueryWrapper<UserPreference>()
                        .eq(UserPreference::getUserId, userId)
                        .orderByDesc(UserPreference::getUpdateTime)
                        .last("LIMIT 1")
        );
    }

    /**
     * 保存用户偏好
     */
    @Transactional
    public void savePreference(Long userId, String heritageType, String favoriteSkill, String venue, String location, String sessionId) {
        // 查询是否已存在偏好
        UserPreference existing = preferenceMapper.selectOne(
                new LambdaQueryWrapper<UserPreference>()
                        .eq(UserPreference::getUserId, userId)
                        .orderByDesc(UserPreference::getUpdateTime)
                        .last("LIMIT 1")
        );

        if (existing != null) {
            // 更新现有偏好
            existing.setHeritageType(heritageType);
            existing.setFavoriteSkill(favoriteSkill);
            existing.setVenue(venue);
            existing.setLocation(location);
            existing.setSessionId(sessionId);
            existing.setUpdateTime(LocalDateTime.now());
            preferenceMapper.updateById(existing);
            log.info("更新用户偏好，userId: {}", userId);
        } else {
            // 新增偏好
            UserPreference preference = UserPreference.builder()
                    .userId(userId)
                    .heritageType(heritageType)
                    .favoriteSkill(favoriteSkill)
                    .venue(venue)
                    .location(location)
                    .sessionId(sessionId)
                    .createTime(LocalDateTime.now())
                    .updateTime(LocalDateTime.now())
                    .build();
            preferenceMapper.insert(preference);
            log.info("新增用户偏好，userId: {}", userId);
        }
    }

    /**
     * 更新用户偏好（部分更新）
     */
    @Transactional
    public void updatePreference(Long userId, String field, String value) {
        UserPreference existing = preferenceMapper.selectOne(
                new LambdaQueryWrapper<UserPreference>()
                        .eq(UserPreference::getUserId, userId)
                        .orderByDesc(UserPreference::getUpdateTime)
                        .last("LIMIT 1")
        );

        if (existing == null) {
            return;
        }

        LambdaUpdateWrapper<UserPreference> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(UserPreference::getId, existing.getId());

        switch (field) {
            case "heritageType":
                wrapper.set(UserPreference::getHeritageType, value);
                break;
            case "favoriteSkill":
                wrapper.set(UserPreference::getFavoriteSkill, value);
                break;
            case "venue":
                wrapper.set(UserPreference::getVenue, value);
                break;
            case "location":
                wrapper.set(UserPreference::getLocation, value);
                break;
        }
        wrapper.set(UserPreference::getUpdateTime, LocalDateTime.now());
        preferenceMapper.update(null, wrapper);
    }
}
