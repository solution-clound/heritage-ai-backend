package com.example.heritage.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
@AllArgsConstructor
@Data
@Builder
@NoArgsConstructor
public class UserAddressResponseDTO {
    private Long id;

    private String receiver;

    private String phone;

    private String province;

    private String city;

    private String district;

    private String detail;

    private String fullAddress;

    private Integer isDefault;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

}
