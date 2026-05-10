package com.example.heritage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.heritage.dto.FileInfoDTO;
import com.example.heritage.dto.FileUploadDTO;
import com.example.heritage.entity.SysFileInfo;
import com.example.heritage.enums.FileBusinessTypeEnum;
import com.example.heritage.enums.FileTypeEnum;
import com.example.heritage.exception.BusinessException;
import com.example.heritage.mapper.SysFileInfoMapper;
import com.example.heritage.service.convert.FileConvert;
import com.example.heritage.util.FileUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@Slf4j
public class FileServe {
    private  final static String BUSSINESS_FILE_RELATIVE_PATH="bussiness";
    @Autowired
    SysFileInfoMapper sysFileInfoMapper;
    public FileInfoDTO uploadFile(MultipartFile file, FileUploadDTO fileUploadDTO, Long id, boolean replaceOld) {
    try {
        if(replaceOld){

        }
        //保存文件到磁盘上
        String filepath = FileUtil.saveFile(file, BUSSINESS_FILE_RELATIVE_PATH, FileUtil.parseBussinessFileTypeToFolerName(fileUploadDTO.getBusinessType()));
        //保存到数据库中 sys_file_info
        SysFileInfo sysFileInfo=createFileInfo(file,fileUploadDTO,filepath,id);
        sysFileInfoMapper.insert(sysFileInfo);

        return FileConvert.convertToDTO(sysFileInfo) ;
    }catch (Exception e){
        log.error("文件上传失败: 文件名={}, 错误={}", file.getOriginalFilename(), e.getMessage(), e);
        throw new BusinessException("文件上传失败: " + e.getMessage());
    }

    }

    private SysFileInfo createFileInfo(MultipartFile file, FileUploadDTO fileUploadDTO, String filepath, Long id) {
        SysFileInfo fileInfo = new SysFileInfo();
        fileInfo.setOriginalName(file.getOriginalFilename());
        fileInfo.setFilePath(filepath);
        fileInfo.setFileSize(file.getSize());
        fileInfo.setFileType(FileTypeEnum.getByFileName(file.getOriginalFilename()).getCode());
        fileInfo.setBusinessType(fileUploadDTO.getBusinessType());
        fileInfo.setBusinessId(fileUploadDTO.getBusinessId());
        fileInfo.setBusinessField(fileUploadDTO.getBusinessField());
        fileInfo.setUploadUserId(id);
        fileInfo.setIsTemp(fileUploadDTO.getIsTemp() != null && fileUploadDTO.getIsTemp() ? 1 : 0);
        fileInfo.setStatus(1);
        // createTime 由 MyBatis-Plus 自动填充，无需手动设置
        return fileInfo;
    }

    public List<FileInfoDTO> getFilesByBusinessField(String businessType, String businessId, String businessField) {
        log.info("查询业务字段文件: 业务类型={}, 业务ID={}, 字段={}", businessType, businessId, businessField);

        LambdaQueryWrapper<SysFileInfo> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysFileInfo::getBusinessType, businessType)
                .eq(SysFileInfo::getBusinessId, businessId)
                .eq(SysFileInfo::getBusinessField, businessField)
                .eq(SysFileInfo::getStatus, 1)
                .orderByDesc(SysFileInfo::getCreateTime);

        List<SysFileInfo> fileList = sysFileInfoMapper.selectList(queryWrapper);
        return convertToDTOList(fileList);
    }
    /**
     * 转换为DTO列表
     */
    private List<FileInfoDTO> convertToDTOList(List<SysFileInfo> fileList) {
        return fileList.stream().map(this::convertToDTO).toList();
    }
    /**
     * 转换为DTO
     */
    private FileInfoDTO convertToDTO(SysFileInfo fileInfo) {
        FileInfoDTO dto = new FileInfoDTO();
        dto.setId(fileInfo.getId());
        dto.setOriginalName(fileInfo.getOriginalName());
        dto.setFilePath(fileInfo.getFilePath());
        dto.setFileSize(fileInfo.getFileSize());
        dto.setFileType(fileInfo.getFileType());
        dto.setBusinessType(fileInfo.getBusinessType());
        dto.setBusinessId(fileInfo.getBusinessId());
        dto.setBusinessField(fileInfo.getBusinessField());
        dto.setUploadUserId(fileInfo.getUploadUserId());
        dto.setIsTemp(fileInfo.isTempFile());
        dto.setStatus(fileInfo.getStatus());
        dto.setCreateTime(fileInfo.getCreateTime());
        dto.setExpireTime(fileInfo.getExpireTime());
        dto.setFileExtension(fileInfo.getFileExtension());
        dto.setIsExpired(fileInfo.isExpired());

        // 设置描述信息
        for (FileTypeEnum fileType : FileTypeEnum.values()) {
            if (fileType.getCode().equals(fileInfo.getFileType())) {
                dto.setFileTypeDesc(fileType.getDesc());
                break;
            }
        }

        FileBusinessTypeEnum businessType = FileBusinessTypeEnum.getByCode(fileInfo.getBusinessType());
        if (businessType != null) {
            dto.setBusinessTypeDesc(businessType.getDesc());
        }

        return dto;
}}

