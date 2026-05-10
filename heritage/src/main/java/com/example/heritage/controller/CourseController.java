package com.example.heritage.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.common.Result;
import com.example.heritage.dto.response.CourseDetailResponseDTO;
import com.example.heritage.dto.response.CourseResponseDTO;
import com.example.heritage.service.CourseService;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RequestMapping("/course")
@RestController
@Slf4j
public class CourseController {

    @Autowired
    CourseService courseService;
    @RequestMapping("/page")
    public Result<Page<CourseResponseDTO>> getCoursePage(
            @Parameter(description = "当前页") @RequestParam(defaultValue = "1") Long current,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") Long size,
            @Parameter(description = "标题关键词") @RequestParam(required = false) String title,
            @Parameter(description = "难度等级") @RequestParam(required = false) String level,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status

    )
    {log.info("分页查询课程列表: page={}, size={}, title={}", current, size, title);
        Page<CourseResponseDTO>response= courseService.getCoursePage(current, size, title, level, status);
        return Result.success(response);
    }

    @GetMapping("/{courseId}")
    public Result<CourseDetailResponseDTO>  getCourseById(@PathVariable String courseId)
    {
        CourseDetailResponseDTO response = courseService.getCourseById(courseId);
        return Result.success(response);
    }

}
