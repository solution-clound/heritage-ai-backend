package com.example.heritage.service.convert;

import com.example.heritage.dto.response.InheritorDetailResponseDTO;
import com.example.heritage.dto.response.InheritorItemResponseDTO;
import com.example.heritage.dto.response.InheritorResponseDTO;
import com.example.heritage.entity.HeritageItem;
import com.example.heritage.entity.Inheritor;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class InheritorConvert {
    public static InheritorResponseDTO entityToResponse(Inheritor inheritor) {
        InheritorResponseDTO response = new InheritorResponseDTO();
        response.setId(inheritor.getId());
        response.setName(inheritor.getName());
        response.setTitle(inheritor.getTitle());
        response.setRegion(inheritor.getRegion());
        response.setBio(inheritor.getBio());
        response.setAvatarFileId(inheritor.getAvatarFileId());
        response.setCreateTime(inheritor.getCreateTime());
        response.setUpdateTime(inheritor.getUpdateTime());
        return response;
    }

    public static void fillAvatarPathBatch(List<InheritorResponseDTO> responseList, Map<Long, String> avatarPathMap) {
        if (responseList == null || responseList.isEmpty() || avatarPathMap == null) {
            return;
        }
        responseList.forEach(response->
                response.setAvatarPath(avatarPathMap.get(response.getAvatarFileId())));
    }

    public static InheritorDetailResponseDTO entityToDetailResponse(Inheritor inheritor) {
        InheritorDetailResponseDTO response = new InheritorDetailResponseDTO();
        response.setId(inheritor.getId());
        response.setName(inheritor.getName());
        response.setTitle(inheritor.getTitle());
        response.setRegion(inheritor.getRegion());
        response.setBio(inheritor.getBio());
        response.setAvatarFileId(inheritor.getAvatarFileId());
        response.setCreateTime(inheritor.getCreateTime());
        response.setUpdateTime(inheritor.getUpdateTime());
        return response;
    }

    public static List<InheritorItemResponseDTO> heritageItemListToInheritorItemResponseList(List<HeritageItem> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        return items.stream()
                .map(InheritorConvert::heritageItemToInheritorItemResponse)
                .collect(Collectors.toList());
    }
    /**
     * 非遗作品实体转传承人关联作品响应DTO
     */
    public static InheritorItemResponseDTO heritageItemToInheritorItemResponse(HeritageItem item) {
        InheritorItemResponseDTO response = new InheritorItemResponseDTO();
        response.setId(item.getId());
        response.setTitle(item.getTitle());
        response.setCategory(item.getCategory());
        response.setRegion(item.getRegion());
        response.setSummary(item.getSummary());
        response.setStatus(item.getStatus());
        response.setStatusName(item.getStatusDisplayName());
        return response;
    }

}
