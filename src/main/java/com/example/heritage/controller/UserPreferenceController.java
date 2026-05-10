package com.example.heritage.controller;

import com.example.heritage.common.Result;
import com.example.heritage.entity.UserPreference;
import com.example.heritage.service.UserPreferenceService;
import com.example.heritage.util.JwtTokenUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/user/preference")
@RequiredArgsConstructor
@CrossOrigin
public class UserPreferenceController {

    private final UserPreferenceService preferenceService;

    /**
     * 获取用户偏好
     */
    @GetMapping
    public Result<Map<String, Object>> getPreference() {
        Long userId = JwtTokenUtils.getCurrentUserId();
        UserPreference preference = preferenceService.getPreference(userId);

        Map<String, Object> result = new HashMap<>();
        if (preference != null) {
            result.put("heritageType", preference.getHeritageType());
            result.put("favoriteSkill", preference.getFavoriteSkill());
            result.put("venue", preference.getVenue());
            result.put("location", preference.getLocation());
        }
        return Result.success(result);
    }

    /**
     * 保存用户偏好
     */
    @PostMapping
    public Result<Void> savePreference(@RequestBody Map<String, String> params) {
        Long userId = JwtTokenUtils.getCurrentUserId();
        String heritageType = params.get("heritageType");
        String favoriteSkill = params.get("favoriteSkill");
        String venue = params.get("venue");
        String location = params.get("location");
        String sessionId = params.get("sessionId");

        preferenceService.savePreference(userId, heritageType, favoriteSkill, venue, location, sessionId);
        return Result.success();
    }

    /**
     * 更新用户偏好（单个字段）
     */
    @PutMapping
    public Result<Void> updatePreference(@RequestParam String field, @RequestParam String value) {
        Long userId = JwtTokenUtils.getCurrentUserId();
        preferenceService.updatePreference(userId, field, value);
        return Result.success();
    }
}
