package com.example.heritage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.heritage.entity.Voucher;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface VoucherMapper extends BaseMapper<Voucher> {

    /**
     * 查询某商户的所有优惠券（含秒杀信息）
     */
    List<Voucher> selectVouchersByShopId(@Param("shopId") Long shopId);

    /**
     * 查询所有秒杀券（带库存+时间）
     */
    List<Voucher> selectSeckillVouchers();
}
