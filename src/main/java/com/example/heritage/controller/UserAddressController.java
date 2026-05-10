package com.example.heritage.controller;

import com.example.heritage.common.Result;
import com.example.heritage.dto.command.UserAddressCreateCommandDTO;
import com.example.heritage.dto.command.UserAddressUpdateCommandDTO;
import com.example.heritage.dto.response.UserAddressResponseDTO;
import com.example.heritage.service.UserAddressService;
import com.example.heritage.util.JwtTokenUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/user/address")
@Slf4j
public class UserAddressController {
    @Autowired
    UserAddressService userAddressService;
    @RequestMapping("/list")
    public Result<List<UserAddressResponseDTO>> getUserAddressList(){
        Long userId = JwtTokenUtils.getCurrentUserId();
        List<UserAddressResponseDTO> list=userAddressService.getUserAddressListById(userId);
        return Result.success(list);
    }
    @PostMapping
    public Result<UserAddressResponseDTO> createNewUserAddress(@RequestBody UserAddressCreateCommandDTO userAddressCreateCommandDTO){
        //获取当前用户
        Long userId = JwtTokenUtils.getCurrentUserId();
        UserAddressResponseDTO userAddressResponseDTO=userAddressService.createAddress(userAddressCreateCommandDTO,userId);
        return  Result.success(userAddressResponseDTO);

    }
    @RequestMapping("/{id}/default")
    public  Result<Void> setDefaultAddress(@PathVariable Long id)
    {
        Long userId = JwtTokenUtils.getCurrentUserId();
        userAddressService.setDefaultAddress(id,userId);
        return Result.success();
    }
    @PutMapping("/{id}")
    public Result<UserAddressResponseDTO> updateAddress(@PathVariable Long id, @RequestBody UserAddressUpdateCommandDTO updateDTO)
    {
        Long userId = JwtTokenUtils.getCurrentUserId();
        UserAddressResponseDTO responseDTO=userAddressService.updateAddress(updateDTO,userId,id);
        return Result.success(responseDTO);
    }
    @DeleteMapping("/{id}")
    public Result<Void> deleteAddress(@PathVariable Long id)
    {
        Long userId = JwtTokenUtils.getCurrentUserId();
        userAddressService.deleteAddress(id,userId);
        return Result.success();
    }
}

