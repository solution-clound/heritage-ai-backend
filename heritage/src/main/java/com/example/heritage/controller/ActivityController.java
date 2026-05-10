package com.example.heritage.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.common.Result;
import com.example.heritage.dto.command.ActivitySignupCreateCommandDTO;
import com.example.heritage.dto.response.ActivityDetailResponseDTO;
import com.example.heritage.dto.response.ActivityResponseDTO;
import com.example.heritage.dto.response.ActivitySignupResponseDTO;
import com.example.heritage.service.ActivityService;
import com.example.heritage.service.ActivitySignupService;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("activity")
@Slf4j
public class ActivityController {

    @Autowired
    ActivityService activityService;
    @Autowired
    ActivitySignupService activitySignupService;
    @GetMapping("/page")
    public Result<Page<ActivityResponseDTO>> getActivityPage(
            @Parameter(description = "当前页") @RequestParam(defaultValue = "1") Long current,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") Long size,
            @Parameter(description = "标题关键词") @RequestParam(required = false) String title,
            @Parameter(description = "活动类型") @RequestParam(required = false) String type,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status
    )
    {
        Page<ActivityResponseDTO> result= activityService.getActivityPage(current,size,title,type,status);
        return Result.success(result);
    }
   @GetMapping("/{activityId}")
    public Result<ActivityDetailResponseDTO> getActivityById(  @Parameter(description = "活动ID") @PathVariable String activityId){
       ActivityDetailResponseDTO response =activityService.getActivityById(activityId);
       return Result.success(response);
   }
   @PostMapping("/signup")
    public Result<ActivitySignupResponseDTO> signupActivity(@RequestBody ActivitySignupCreateCommandDTO createDTO)
   {
      ActivitySignupResponseDTO response=  activitySignupService.createSignup(createDTO);
       return Result.success(response);
   }
}
