package com.example.heritage.service.convert;

import com.example.heritage.dto.FileInfoDTO;
import com.example.heritage.entity.SysFileInfo;
import com.example.heritage.enums.FileBusinessTypeEnum;
import com.example.heritage.enums.FileTypeEnum;

public class FileConvert {

    public static FileInfoDTO convertToDTO(SysFileInfo sysFileInfo) {
        FileInfoDTO dto = new FileInfoDTO();
        dto.setId(sysFileInfo.getId());
        dto.setOriginalName(sysFileInfo.getOriginalName());
        dto.setFilePath(sysFileInfo.getFilePath());
        dto.setFileSize(sysFileInfo.getFileSize());
        dto.setFileType(sysFileInfo.getFileType());
        dto.setBusinessType(sysFileInfo.getBusinessType());
        dto.setBusinessId(sysFileInfo.getBusinessId());
        dto.setBusinessField(sysFileInfo.getBusinessField());
        dto.setUploadUserId(sysFileInfo.getUploadUserId());
        dto.setIsTemp(sysFileInfo.isTempFile());
        dto.setStatus(sysFileInfo.getStatus());
        dto.setCreateTime(sysFileInfo.getCreateTime());
        dto.setExpireTime(sysFileInfo.getExpireTime());
        dto.setFileExtension(sysFileInfo.getFileExtension());
        dto.setIsExpired(sysFileInfo.isExpired());

        // 设置描述信息
        for (FileTypeEnum fileType : FileTypeEnum.values()) {
            if (fileType.getCode().equals(sysFileInfo.getFileType())) {
                dto.setFileTypeDesc(fileType.getDesc());
                break;
            }
        }

        FileBusinessTypeEnum businessType = FileBusinessTypeEnum.getByCode(sysFileInfo.getBusinessType());
        if (businessType != null) {
            dto.setBusinessTypeDesc(businessType.getDesc());
        }

        return dto;
    }

}
