package com.example.heritage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.heritage.dto.command.UserAddressCreateCommandDTO;
import com.example.heritage.dto.command.UserAddressUpdateCommandDTO;
import com.example.heritage.dto.response.UserAddressResponseDTO;
import com.example.heritage.entity.UserAddress;
import com.example.heritage.exception.BusinessException;
import com.example.heritage.mapper.UserAddressMapper;
import com.example.heritage.service.convert.UserAddressConvert;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class UserAddressService {
    @Autowired
    UserAddressMapper userAddressMapper;
    public UserAddressResponseDTO getAddressById(Long addressId) {
        UserAddress userAddress = userAddressMapper.selectById(addressId);
        if (userAddress == null) {
            return null;
        }
        return UserAddressConvert.toResponseDTO(userAddress);
    }

    public List<UserAddressResponseDTO> getUserAddressListById(Long userId) {
        LambdaQueryWrapper<UserAddress> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserAddress::getUserId,userId);
        queryWrapper.orderByDesc(UserAddress::getIsDefault);
        queryWrapper.orderByDesc(UserAddress::getCreateTime);

        List<UserAddress> list = userAddressMapper.selectList(queryWrapper);
        List<UserAddressResponseDTO> list2=new ArrayList<>();
        for (UserAddress userAddress : list) {
            list2.add(UserAddressConvert.toResponseDTO(userAddress));
        }
        return list2;
     }

    public UserAddressResponseDTO createAddress(UserAddressCreateCommandDTO userAddressCreateCommandDTO, Long userId) {
    //如果你添加的是默认地址。需要把之前的默认地址修改一下
        if(userAddressCreateCommandDTO.getIsDefault()!=null&&userAddressCreateCommandDTO.getIsDefault()
        ){
            unsetUserDefaultAddress(userId);
        }
        UserAddress userAddress=UserAddressConvert.toEntity(userAddressCreateCommandDTO,userId);
        userAddressMapper.insert(userAddress);
        return UserAddressConvert.toResponseDTO(userAddress);
            //
    }

    private void unsetUserDefaultAddress(Long userId) {
        LambdaUpdateWrapper<UserAddress> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(UserAddress::getUserId,userId);
        updateWrapper.eq(UserAddress::getIsDefault,1);
        updateWrapper.set(UserAddress::getIsDefault,0);
        userAddressMapper.update(null,updateWrapper);

    }

    public void setDefaultAddress(Long id, Long userId) {
        UserAddress userAddress = userAddressMapper.selectById(id);
        if(userAddress==null){
            throw new BusinessException("收货地址不存在");

        }
        if(!userAddress.getUserId().equals(userId))
        {
            throw new BusinessException("无权限修改别人的收获地址");
        }
        //将以前的默认收获地址变成非默认
        unsetUserDefaultAddress(userId);

        userAddress.setIsDefault(1);
        userAddressMapper.updateById(userAddress);
    }

    public UserAddressResponseDTO updateAddress(UserAddressUpdateCommandDTO updateDTO, Long userId,Long id) {
        UserAddress userAddress = userAddressMapper.selectById(id);
        if(userAddress==null){
            throw new BusinessException("收货地址不存在");
        }
        if(!userAddress.getUserId().equals(userId))
        {
            throw new BusinessException("无权限修改别人的收获地址");
        }
        if (updateDTO.getIsDefault() != null && updateDTO.getIsDefault()) {
            unsetUserDefaultAddress(userId);
        }
        UserAddressConvert.updateEntity(updateDTO,userAddress);
        userAddressMapper.updateById(userAddress);
        return UserAddressConvert.toResponseDTO(userAddress);
    }

    public void deleteAddress(Long id, Long userId) {
        // 1. 先获取要删除的地址
        UserAddress userAddress = userAddressMapper.selectById(id);
        if(userAddress==null){
            throw new BusinessException("收货地址不存在");

        }

        if(!userAddress.getUserId().equals(userId))
        {
            throw new BusinessException("无权限修改别人的收获地址");
        }
        // 2. 检查是否是默认地址
        Integer isDefault = userAddress.getIsDefault(); // 假设实体类里有这个字段，如 is_default
// 3. 执行删除

        userAddressMapper.deleteById(userAddress);
        // 4. 如果删除的是默认地址，需要把该用户的下一个地址设为默认
        if (isDefault==1) {
            LambdaQueryWrapper<UserAddress> queryWrapper = new LambdaQueryWrapper<>();
            // 查询该用户剩下的所有地址，按创建时间或更新时间排序
            queryWrapper.eq(UserAddress::getUserId, userId)
                    .orderByAsc(UserAddress::getCreateTime); // 或 orderByDesc

            List<UserAddress> remainingAddresses = userAddressMapper.selectList(queryWrapper);

            // 如果还有其他地址，就把第一个设为默认
            if (!remainingAddresses.isEmpty()) {
                UserAddress newDefault = remainingAddresses.get(0);
                newDefault.setIsDefault(1);
                userAddressMapper.updateById(newDefault);
            }
        }
    }
}
