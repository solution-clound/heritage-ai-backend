package com.example.heritage.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户分页列表返回DTO（不含密码等敏感字段）
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UserPageResponseDTO {
    private Long id;
    private String username;
    private String email;
    private String name;
    private String nickname;
    private String avatar;
    private String phone;
    private String sex;
    private String userType;
    private String userTypeText;
    private Integer status;
    private String statusText;
    private LocalDateTime createdAt;
}
