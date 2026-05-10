package com.example.heritage.dto.command;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@Data
@NoArgsConstructor
@Builder
public class UserResetPasswordCommandDTO {

    private String username;


    private String email;


    private String phone;


    private String newPassword;
}
