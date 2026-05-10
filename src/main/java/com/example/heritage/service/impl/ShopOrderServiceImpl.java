package com.example.heritage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.dto.command.ShopOrderCreateCommandDTO;
import com.example.heritage.dto.query.ShopOrderQueryDTO;
import com.example.heritage.dto.response.ShopOrderDetailResponseDTO;
import com.example.heritage.dto.response.ShopOrderListResponseDTO;
import com.example.heritage.entity.ShopOrder;
import com.example.heritage.entity.ShopOrderItem;
import com.example.heritage.entity.ShopProduct;
import com.example.heritage.entity.Voucher;
import com.example.heritage.enums.OrderStatus;
import com.example.heritage.exception.BusinessException;
import com.example.heritage.mapper.ShopOrderItemMapper;
import com.example.heritage.mapper.ShopOrderMapper;
import com.example.heritage.service.ShopOrderService;
import com.example.heritage.service.IVoucherService;
import com.example.heritage.service.ShopProductService;
import com.example.heritage.service.UserAddressService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ShopOrderServiceImpl implements ShopOrderService {

    @Autowired
    private ShopOrderMapper shopOrderMapper;
    @Autowired
    private ShopOrderItemMapper shopOrderItemMapper;
    @Autowired
    private UserAddressService userAddressService;
    @Autowired
    private ShopProductService shopProductService;
    @Autowired
    private IVoucherService voucherService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopOrderDetailResponseDTO createOrder(ShopOrderCreateCommandDTO command, Long userId) {
        // 1. 参数校验
        if (command.getProductId() == null || command.getQuantity() == null || command.getQuantity() <= 0) {
            throw new BusinessException("商品信息不完整");
        }
        if (command.getAddressId() == null) {
            throw new BusinessException("收货地址不能为空");
        }
        
        // 2. 查询商品信息
        ShopProduct product = shopProductService.getById(command.getProductId());
        if (product == null) {
            throw new BusinessException("商品不存在");
        }
        
        // 3. 生成订单号
        String orderNo = generateOrderNo();
        
        // 4. 计算订单金额
        BigDecimal price = product.getPrice() != null ? product.getPrice() : BigDecimal.ZERO;
        BigDecimal subtotal = price.multiply(BigDecimal.valueOf(command.getQuantity()));
        BigDecimal totalAmount = subtotal;
        BigDecimal payAmount = totalAmount;

        // 4.1 优惠券抵扣
        if (command.getVoucherId() != null) {
            Voucher voucher = voucherService.getById(command.getVoucherId());
            if (voucher != null && voucher.getType() == 1 && voucher.getStatus() == 1) {
                BigDecimal discount = BigDecimal.ZERO;
                if (voucher.getDiscountType() == 1) {
                    // 满减券
                    if (totalAmount.compareTo(voucher.getMeetAmount()) >= 0) {
                        discount = voucher.getDiscount();
                    }
                } else if (voucher.getDiscountType() == 2) {
                    // 折扣券
                    discount = totalAmount.multiply(BigDecimal.ONE.subtract(
                        BigDecimal.ONE.divide(voucher.getDiscount(), 4, java.math.RoundingMode.HALF_UP)));
                }
                if (discount.compareTo(BigDecimal.ZERO) > 0) {
                    payAmount = totalAmount.subtract(discount).max(BigDecimal.ZERO);
                    log.info("【优惠券】订单 {} 使用优惠券 {}，折扣金额：{}，应付：{}", orderNo, voucher.getId(), discount, payAmount);
                }
            }
        }
        
        // 5. 创建订单
        ShopOrder order = new ShopOrder();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setTotalAmount(totalAmount);
        order.setPayAmount(payAmount);
        order.setStatus(OrderStatus.PENDING.getCode());
        order.setPayType(command.getPayType());
        order.setReceiverAddressId(command.getAddressId());
        order.setRemark(command.getRemark());
        order.setCreateTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        
        shopOrderMapper.insert(order);
        
        // 6. 创建订单商品明细（填入真实商品信息）
        ShopOrderItem item = new ShopOrderItem();
        item.setOrderId(order.getId());
        item.setProductId(product.getId());
        item.setSkuId(product.getId()); // 用商品ID当sku
        item.setTitle(product.getTitle());
        item.setSkuTitle(product.getSubtitle());
        item.setPrice(price);
        item.setQuantity(command.getQuantity());
        item.setSubtotal(subtotal);
        shopOrderItemMapper.insert(item);
        
        log.info("创建订单成功，订单号：{}，商品：{}，实付金额：{}", orderNo, product.getTitle(), subtotal);
        
        // 7. 返回订单详情
        return getOrderDetail(order.getId(), userId);
    }

    @Override
    public Page<ShopOrderListResponseDTO> getOrderPage(ShopOrderQueryDTO queryDTO, Long userId) {
        Page<ShopOrder> page = new Page<>(queryDTO.getPage(), queryDTO.getPageSize());
        
        LambdaQueryWrapper<ShopOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ShopOrder::getUserId, userId);
        if (queryDTO.getStatus() != null) {
            wrapper.eq(ShopOrder::getStatus, queryDTO.getStatus());
        }
        wrapper.orderByDesc(ShopOrder::getCreateTime);
        
        Page<ShopOrder> orderPage = shopOrderMapper.selectPage(page, wrapper);
        
        // 转换为响应DTO
        Page<ShopOrderListResponseDTO> result = new Page<>(orderPage.getCurrent(), orderPage.getSize(), orderPage.getTotal());
        List<ShopOrderListResponseDTO> records = orderPage.getRecords().stream().map(order -> {
            ShopOrderListResponseDTO dto = ShopOrderListResponseDTO.builder()
                    .id(order.getId())
                    .orderNo(order.getOrderNo())
                    .totalAmount(order.getTotalAmount())
                    .payAmount(order.getPayAmount())
                    .status(order.getStatus())
                    .statusDesc(OrderStatus.getDescription(order.getStatus()))
                    .payType(order.getPayType())
                    .createTime(order.getCreateTime())
                    .build();
            
            // 查询订单商品明细
            List<ShopOrderItem> items = shopOrderItemMapper.selectList(
                    new LambdaQueryWrapper<ShopOrderItem>().eq(ShopOrderItem::getOrderId, order.getId()));
            dto.setTotalItemCount(items.size());
            
            // 填充商品标题和封面
            if (!items.isEmpty()) {
                ShopOrderItem firstItem = items.get(0);
                dto.setProductTitle(firstItem.getTitle());
            }
            
            return dto;
        }).collect(Collectors.toList());
        
        result.setRecords(records);
        return result;
    }

    @Override
    public ShopOrderDetailResponseDTO getOrderDetail(Long orderId, Long userId) {
        ShopOrder order = shopOrderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        // 校验是否本人的订单
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException("无权查看该订单");
        }
        
        // 查询订单商品
        List<ShopOrderItem> items = shopOrderItemMapper.selectList(
                new LambdaQueryWrapper<ShopOrderItem>().eq(ShopOrderItem::getOrderId, orderId));
        
        // 查询收货地址
        var addressDTO = userAddressService.getAddressById(order.getReceiverAddressId());
        
        // 构建响应
        ShopOrderDetailResponseDTO.ReceiverAddressDTO address = null;
        if (addressDTO != null) {
            address = ShopOrderDetailResponseDTO.ReceiverAddressDTO.builder()
                    .receiver(addressDTO.getReceiver())
                    .phone(addressDTO.getPhone())
                    .province(addressDTO.getProvince())
                    .city(addressDTO.getCity())
                    .district(addressDTO.getDistrict())
                    .detail(addressDTO.getDetail())
                    .fullAddress(addressDTO.getFullAddress())
                    .build();
        }
        
        List<ShopOrderDetailResponseDTO.OrderItemDTO> itemDTOs = items.stream().map(item ->
                ShopOrderDetailResponseDTO.OrderItemDTO.builder()
                        .id(item.getId())
                        .productId(item.getProductId())
                        .skuId(item.getSkuId())
                        .title(item.getTitle())
                        .skuTitle(item.getSkuTitle())
                        .price(item.getPrice())
                        .quantity(item.getQuantity())
                        .subtotal(item.getSubtotal())
                        .build()
        ).collect(Collectors.toList());
        
        return ShopOrderDetailResponseDTO.builder()
                .id(order.getId())
                .orderNo(order.getOrderNo())
                .totalAmount(order.getTotalAmount())
                .payAmount(order.getPayAmount())
                .status(order.getStatus())
                .statusDesc(OrderStatus.getDescription(order.getStatus()))
                .payType(order.getPayType())
                .payTime(order.getPayTime())
                .logisticsNo(order.getLogisticsNo())
                .remark(order.getRemark())
                .createTime(order.getCreateTime())
                .updateTime(order.getUpdateTime())
                .receiverAddress(address)
                .orderItems(itemDTOs)
                .build();
    }

    @Override
    public void cancelOrder(Long orderId, Long userId) {
        ShopOrder order = shopOrderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException("无权取消该订单");
        }
        
        // 只有待支付状态可以取消
        if (!OrderStatus.PENDING.getCode().equals(order.getStatus())) {
            throw new BusinessException("当前状态不允许取消订单");
        }
        
        order.setStatus(OrderStatus.CLOSED.getCode());
        order.setUpdateTime(LocalDateTime.now());
        shopOrderMapper.updateById(order);
        
        log.info("取消订单成功，订单号：{}", order.getOrderNo());
    }

    @Override
    public void confirmReceipt(Long orderId, Long userId) {
        ShopOrder order = shopOrderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException("无权操作该订单");
        }
        
        // 只有已发货状态可以确认收货
        if (!OrderStatus.SHIPPED.getCode().equals(order.getStatus())) {
            throw new BusinessException("当前状态不允许确认收货");
        }
        
        order.setStatus(OrderStatus.COMPLETED.getCode());
        order.setUpdateTime(LocalDateTime.now());
        shopOrderMapper.updateById(order);
        
        log.info("确认收货成功，订单号：{}", order.getOrderNo());
    }

    @Override
    public void payOrder(Long orderId, Long userId) {
        ShopOrder order = shopOrderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException("无权操作该订单");
        }
        
        // 只有待支付状态可以支付
        if (!OrderStatus.PENDING.getCode().equals(order.getStatus())) {
            throw new BusinessException("当前状态不允许支付");
        }
        
        order.setStatus(OrderStatus.PAID.getCode());
        order.setPayTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        shopOrderMapper.updateById(order);
        
        log.info("支付成功，订单号：{}", order.getOrderNo());
    }

    @Override
    public List<ShopOrderCountDTO> getOrderCountByStatus(Long userId) {
        // 查询各状态订单数量
        List<ShopOrder> orders = shopOrderMapper.selectList(
                new LambdaQueryWrapper<ShopOrder>().eq(ShopOrder::getUserId, userId));
        
        return orders.stream()
                .collect(Collectors.groupingBy(ShopOrder::getStatus, Collectors.counting()))
                .entrySet().stream()
                .map(entry -> {
                    ShopOrderCountDTO dto = new ShopOrderCountDTO();
                    dto.setStatus(entry.getKey());
                    dto.setCount(entry.getValue());
                    return dto;
                })
                .collect(Collectors.toList());
    }

    /**
     * 生成订单号
     */
    private String generateOrderNo() {
        return "ORD" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
