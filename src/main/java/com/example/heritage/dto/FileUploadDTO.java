package com.example.heritage.dto;

import lombok.Data;

@Data
public class FileUploadDTO {
    //业务类型
    private  String businessType;
    //业务对象ID
    private String businessId;
    //字段名
    private String businessField;
    private  Boolean isTemp;
}
