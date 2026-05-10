package com.example.heritage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.heritage.entity.VoucherOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface VoucherOrderMapper extends BaseMapper<VoucherOrder> {

    /**
     * 查询用户是否已购买过某优惠券（用于一人一单校验）
     */
    int countByUserIdAndVoucherId(@Param("userId") Long userId, @Param("voucherId") Long voucherId);

    /**
     * 查询用户的所有优惠券订单
     */
    List<VoucherOrder> selectByUserId(@Param("userId") Long userId);
}
