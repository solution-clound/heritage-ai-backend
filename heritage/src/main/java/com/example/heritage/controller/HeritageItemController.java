package com.example.heritage.controller;


import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.common.Result;
import com.example.heritage.dto.command.HeritageItemCreateCommandDTO;
import com.example.heritage.dto.query.HeritageItemListQueryDTO;
import com.example.heritage.dto.response.HeritageItemDetailResponseDTO;
import com.example.heritage.service.HeritageItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

@RequestMapping("/heritage-item")
@Slf4j
@RestController

public class HeritageItemController {
   @Resource
   HeritageItemService heritageItemService;
    @GetMapping("/page")
    public Result<Page<HeritageItemDetailResponseDTO>> getHeritageItemPage(
            @Parameter(description = "当前页") @RequestParam(defaultValue = "1") Integer currentPage,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") Integer size,
            @Parameter(description = "标题关键词") @RequestParam(required = false) String title,
            @Parameter(description = "类别") @RequestParam(required = false) String category,
            @Parameter(description = "地区") @RequestParam(required = false) String region,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status,
            @Parameter(description = "创建人ID") @RequestParam(required = false) String creatorId,
            @Parameter(description = "开始时间") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束时间") @RequestParam(required = false) String endDate,
            @Parameter(description = "排序字段") @RequestParam(defaultValue = "create_time") String orderBy,
            @Parameter(description = "排序方向") @RequestParam(defaultValue = "desc") String orderDirection)
    {

        HeritageItemListQueryDTO queryDTO = new HeritageItemListQueryDTO();
        queryDTO.setCurrentPage(currentPage);
        queryDTO.setSize(size);
        queryDTO.setTitle(title);
        queryDTO.setCategory(category);
        queryDTO.setRegion(region);
        queryDTO.setStatus(status);
        queryDTO.setCreatorId(creatorId);
        queryDTO.setStartDate(startDate);
        queryDTO.setEndDate(endDate);
        queryDTO.setOrderBy(orderBy);
        queryDTO.setOrderDirection(orderDirection);
        Page<HeritageItemDetailResponseDTO> response=heritageItemService.getHeritageItemPage(queryDTO);
        return Result.success(response);



    }
    //查看作品
    @RequestMapping("/{itemId}")
    public  Result<HeritageItemDetailResponseDTO> getHeritageItemById(@PathVariable String itemId)
    {
       HeritageItemDetailResponseDTO responseDTO=heritageItemService.getHeritageById(itemId);
       return Result.success(responseDTO);
    }

    @Operation(summary = "搜索作品", description = "根据关键词搜索非遗作品")
    @GetMapping("/search")
    public  Result<List<HeritageItemDetailResponseDTO>> searchItems(@RequestParam String keyword,@RequestParam
            (defaultValue = "20") Integer limit   )
    {
        List<HeritageItemDetailResponseDTO> response=heritageItemService.searchItems(keyword,limit);

        return Result.success(response);
    }

    @PostMapping("/create")
    public Result<HeritageItemDetailResponseDTO> createHeritageItem(
            @Valid @RequestBody HeritageItemCreateCommandDTO createDTO
    )
    {
        HeritageItemDetailResponseDTO response=heritageItemService.createHeritage(createDTO);
        return Result.success("作品创建成功",response);
    }

    @DeleteMapping("/{itemId}")
    public Result<Void> deleteHeritageItem(@PathVariable String itemId)
    {
        heritageItemService.deleteHeritageItem(itemId);
        return Result.success();
    }

    /**
     * 发布作品
     */
    @Operation(summary = "发布作品", description = "将作品状态更改为已发布")
    @PostMapping("/{itemId}/publish")
    public Result<Void> publishHeritageItem(
            @Parameter(description = "作品ID") @PathVariable String itemId) {
        log.info("发布作品请求: itemId={}", itemId);
        heritageItemService.publishHeritageItem(itemId);
        return Result.success();
    }
    @PostMapping("/{itemId}/offline")
    public Result<Void> offlineItem(
            @Parameter(description = "作品ID") @PathVariable String itemId) {

        heritageItemService.offlineHeritageItem(itemId);
        return Result.success();
    }
}
