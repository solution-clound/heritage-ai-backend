package com.example.heritage.controller;

import com.example.heritage.common.Result;
import com.example.heritage.dto.FileInfoDTO;
import com.example.heritage.dto.FileUploadDTO;
import com.example.heritage.dto.response.UserDetailResponseDTO;
import com.example.heritage.service.FileServe;
import com.example.heritage.util.JwtTokenUtils;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Slf4j
@RequestMapping("/file")
public class FileController {
    @Autowired
    FileServe fileServe;
    @RequestMapping("/upload")
    public Result<FileInfoDTO> uploadFile(@Parameter(description = "上传的文件") @RequestParam("file") MultipartFile file,
                                   @Parameter(description = "业务类型") @RequestParam("businessType") String businessType,
                                   @Parameter(description = "业务对象ID") @RequestParam("businessId") String businessId,
                                   @Parameter(description = "业务字段名") @RequestParam(value = "businessField", required = false) String businessField,
                                   @Parameter(description = "是否替换旧文件") @RequestParam(value = "replaceOld", defaultValue = "false") boolean replaceOld )
    {
        //把页面传递的信息封装成实体
        FileUploadDTO fileUploadDTO=buildFileUploadDTO(businessType,businessId,businessField,false);
        UserDetailResponseDTO currentUser = JwtTokenUtils.getCurrentUser();
        FileInfoDTO fileInfoDTO=fileServe.uploadFile(file,fileUploadDTO,currentUser.getId(),replaceOld);

        return Result.success("上传成功",fileInfoDTO);
    }

    private FileUploadDTO buildFileUploadDTO(String businessType, String businessId, String businessField, Boolean isTemp) {
        FileUploadDTO fileUploadDTO = new FileUploadDTO();
        fileUploadDTO.setBusinessType(businessType);
        fileUploadDTO.setBusinessId(businessId);
        fileUploadDTO.setBusinessField(businessField);
        fileUploadDTO.setIsTemp(isTemp);
        return  fileUploadDTO;
    }

}
