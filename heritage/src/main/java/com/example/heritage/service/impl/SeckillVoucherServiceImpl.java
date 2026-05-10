package com.example.heritage.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.heritage.entity.SeckillVoucher;
import com.example.heritage.mapper.SeckillVoucherMapper;
import com.example.heritage.service.ISeckillVoucherService;
import org.springframework.stereotype.Service;

/**
 * 秒杀优惠券 Service 实现
 */
@Service
public class SeckillVoucherServiceImpl
        extends ServiceImpl<SeckillVoucherMapper, SeckillVoucher>
        implements ISeckillVoucherService {
}
