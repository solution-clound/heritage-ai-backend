package com.example.heritage.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.common.Result;
import com.example.heritage.dto.response.InheritorDetailResponseDTO;
import com.example.heritage.dto.response.InheritorResponseDTO;
import com.example.heritage.service.InheritorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RequestMapping("/inheritor")
@RestController
@Slf4j
public class InheritorController {
    @Autowired
    InheritorService inheritorService;
    /**
     * 分页查询传承人列表
     */
    @Operation(summary = "分页查询传承人列表", description = "根据条件分页查询传承人列表")
    @GetMapping("/page")
    public Result <Page<InheritorResponseDTO>> showInheritorList(
            @Parameter(description = "当前页") @RequestParam(defaultValue = "1") Long current,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") Long size,
            @Parameter(description = "姓名关键词") @RequestParam(required = false) String name,
            @Parameter(description = "称号") @RequestParam(required = false) String title,
            @Parameter(description = "地区") @RequestParam(required = false) String region
    ){
       Page<InheritorResponseDTO> result= inheritorService.getInheritorPage(current,size,name,title,region);
        return Result.success(result);
    }

    @GetMapping("/{inheritorId}")
    public Result<InheritorDetailResponseDTO> getInheritorById(@PathVariable String inheritorId)
    {
        InheritorDetailResponseDTO inheritorResponseDTO=inheritorService.getInheritorById(inheritorId);
       return Result.success(inheritorResponseDTO);
    }
}
