package com.example.heritage.dto.command;

import lombok.Data;

@Data
public class UserAddressCreateCommandDTO {
    //收货人
    private String receiver;


    private String phone;


    private String province;


    private String city;


    private String district;


    private String detail;


    private Boolean isDefault;
}
