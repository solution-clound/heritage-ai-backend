package com.example.heritage.service.convert;

import com.example.heritage.dto.command.HeritageItemCreateCommandDTO;
import com.example.heritage.dto.response.HeritageItemDetailResponseDTO;
import com.example.heritage.dto.response.HeritageItemMediaResponseDTO;
import com.example.heritage.entity.HeritageItem;
import com.example.heritage.entity.SysFileInfo;
import com.example.heritage.enums.HeritageItemStatus;
import com.example.heritage.util.JwtTokenUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class HeritageItemConvert {
    /**
     * 实体转详情响应DTO
     */
    public static HeritageItemDetailResponseDTO entityToDetailResponse(HeritageItem item) {
        if (item == null) {
            return null;
        }

        HeritageItemDetailResponseDTO response = new HeritageItemDetailResponseDTO();
        response.setId(item.getId());
        response.setTitle(item.getTitle());
        response.setCategory(item.getCategory());
        response.setRegion(item.getRegion());
        response.setAddress(item.getAddress());
        response.setLng(item.getLng());
        response.setLat(item.getLat());
        response.setSummary(item.getSummary());
        response.setDescription(item.getDescription());
        response.setStatus(item.getStatus());
        response.setStatusName(item.getStatusDisplayName());
        response.setCreatorId(item.getCreatorId());
        response.setCoverFileId(item.getCoverFileId());
        response.setPublishTime(item.getPublishTime());
        response.setCreateTime(item.getCreateTime());
        response.setUpdateTime(item.getUpdateTime());

        return response;
    }

    public static void fillCreatorInfoBatch(List<HeritageItemDetailResponseDTO> records, Map<String, String> creatorNameMap) {
        if (records != null && creatorNameMap != null) {
            records.forEach(response -> {
                String creatorName = creatorNameMap.get(response.getCreatorId());
                if (creatorName != null) {
                    response.setCreatorName(creatorName);
                }
            });
        }
    }

    public static List<HeritageItemMediaResponseDTO> fileInfoListToMediaResponseList(List<SysFileInfo> fileInfoList) {
        if (fileInfoList == null || fileInfoList.isEmpty()) {
            return List.of();
        }

        return fileInfoList.stream()
                .map(HeritageItemConvert::fileInfoToMediaResponse)
                .collect(Collectors.toList());
    }

    private static HeritageItemMediaResponseDTO fileInfoToMediaResponse(SysFileInfo sysFileInfo) {
            if (sysFileInfo==null){
                return null;

            }
            HeritageItemMediaResponseDTO response=new HeritageItemMediaResponseDTO();
            response.setId(sysFileInfo.getId());
            response.setFileId(sysFileInfo.getId());
            response.setFilePath(sysFileInfo.getFilePath());
            response.setFileSize(sysFileInfo.getFileSize());
            response.setOriginalName(sysFileInfo.getOriginalName());
            response.setType(sysFileInfo.getFileType());
            response.setSort(0);
            return response;
        }

    public static HeritageItem createCommandToEntity(HeritageItemCreateCommandDTO createDTO, String creatorId) {
        // 确定最终状态：管理员创建的非草稿作品可以直接发布
        Integer finalStatus = determineFinalStatus(createDTO.getStatus());

        HeritageItem item = HeritageItem.builder()
                .id(createDTO.getId()) // 使用前端传来的UUID
                .title(createDTO.getTitle())
                .category(createDTO.getCategory())
                .region(createDTO.getRegion())
                .summary(createDTO.getSummary())
                .description(createDTO.getDescription())
                .status(finalStatus)
                .creatorId(creatorId)
                // createTime 和 updateTime 由 MyBatis-Plus 自动填充，无需手动设置
                .build();

        // 如果状态为已发布，设置发布时间
        if (HeritageItemStatus.PUBLISHED.getCode().equals(item.getStatus())) {
            item.setPublishTime(LocalDateTime.now());
        }

        return item;
    }


    /**
     * 确定作品的最终状态
     * 管理员创建的非草稿作品可以直接发布，跳过审核
     *
     * 业务规则：
     * 1. 未指定状态 -> 草稿
     * 2. 指定草稿状态 -> 保持草稿
     * 3. 管理员指定待审/已发布 -> 直接发布
     * 4. 普通用户指定待审/已发布 -> 待审状态
     *
     * @param requestedStatus 前端请求的状态
     * @return 最终确定的状态
     */
    private static Integer determineFinalStatus(Integer requestedStatus) {
        // 如果没有指定状态，默认为草稿
        if (requestedStatus == null) {
            return HeritageItemStatus.DRAFT.getCode();
        }

        // 如果是草稿状态，保持不变
        if (HeritageItemStatus.DRAFT.getCode().equals(requestedStatus)) {
            return requestedStatus;
        }

        // 检查当前用户是否为管理员
        boolean isAdmin = JwtTokenUtils.isAdmin();

        // 管理员创建的非草稿作品直接发布
        if (isAdmin && (HeritageItemStatus.PENDING.getCode().equals(requestedStatus)
                || HeritageItemStatus.PUBLISHED.getCode().equals(requestedStatus))) {
            return HeritageItemStatus.PUBLISHED.getCode();
        }

        // 普通用户创建的非草稿作品设为待审状态
        if (!isAdmin && (HeritageItemStatus.PENDING.getCode().equals(requestedStatus)
                || HeritageItemStatus.PUBLISHED.getCode().equals(requestedStatus))) {
            return HeritageItemStatus.PENDING.getCode();
        }

        // 其他情况保持原状态
        return requestedStatus;
    }
}
