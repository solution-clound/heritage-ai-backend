package com.example.heritage.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.common.Result;
import com.example.heritage.dto.response.AdminOrderResponseDTO;
import com.example.heritage.entity.ShopOrder;
import com.example.heritage.entity.ShopOrderItem;
import com.example.heritage.entity.UserAddress;
import com.example.heritage.mapper.ShopOrderItemMapper;
import com.example.heritage.mapper.ShopOrderMapper;
import com.example.heritage.mapper.UserAddressMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/shop/order")
@Slf4j
public class ShopOrderController {

    @Autowired
    private ShopOrderMapper orderMapper;

    @Autowired
    private ShopOrderItemMapper orderItemMapper;

    @Autowired
    private UserAddressMapper userAddressMapper;

    private static final Map<Integer, String> STATUS_MAP = Map.of(
            0, "待支付",
            1, "已支付",
            2, "已发货",
            3, "配送中",
            4, "已完成",
            5, "已取消",
            6, "退款中",
            7, "已退款"
    );

    private void enrichOrderDto(AdminOrderResponseDTO dto, ShopOrder order,
                               List<ShopOrderItem> items, UserAddress addr) {
        BeanUtils.copyProperties(order, dto);
        dto.setStatusText(STATUS_MAP.getOrDefault(order.getStatus(), "未知状态"));
        dto.setLogisticsNo(order.getLogisticsNo());

        String payTypeName = "未知";
        if ("ALI".equals(order.getPayType())) payTypeName = "支付宝";
        else if ("WECHAT".equals(order.getPayType())) payTypeName = "微信支付";
        else if ("UNPAID".equals(order.getPayType())) payTypeName = "未支付";
        dto.setPayTypeName(payTypeName);

        if (items != null && !items.isEmpty()) {
            dto.setItems(items.stream().map(item -> {
                AdminOrderResponseDTO.OrderItemDTO itemDTO = new AdminOrderResponseDTO.OrderItemDTO();
                BeanUtils.copyProperties(item, itemDTO);
                return itemDTO;
            }).collect(Collectors.toList()));
            dto.setItemCount(items.stream().mapToInt(ShopOrderItem::getQuantity).sum());
            dto.setMainProductTitle(items.get(0).getTitle());
        } else {
            dto.setItems(Collections.emptyList());
        }

        if (addr != null) {
            dto.setReceiverAddress(AdminOrderResponseDTO.AddressDTO.builder()
                    .id(addr.getId())
                    .userId(addr.getUserId())
                    .receiver(addr.getReceiver())
                    .phone(addr.getPhone())
                    .province(addr.getProvince())
                    .city(addr.getCity())
                    .district(addr.getDistrict())
                    .detail(addr.getDetail())
                    .fullAddress(addr.getFullAddress())
                    .isDefault(addr.getIsDefault())
                    .build());
        }
    }

    /**
     * 管理员订单分页列表
     */
    @GetMapping("/admin/page")
    public Result<IPage<AdminOrderResponseDTO>> adminOrderPage(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size) {
        try {
            Page<ShopOrder> page = new Page<>(current, size);
            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ShopOrder>();
            wrapper.orderByDesc(ShopOrder::getCreateTime);
            IPage<ShopOrder> orderPage = orderMapper.selectPage(page, wrapper);

            List<Long> orderIds = orderPage.getRecords().stream()
                    .map(ShopOrder::getId).collect(Collectors.toList());

            // 提前构建为 final
            final Map<Long, List<ShopOrderItem>> itemsMap;
            final Map<Long, UserAddress> addressesMap;
            if (orderIds.isEmpty()) {
                itemsMap = Collections.emptyMap();
                addressesMap = Collections.emptyMap();
            } else {
                var itemWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ShopOrderItem>();
                itemWrapper.in(ShopOrderItem::getOrderId, orderIds);
                List<ShopOrderItem> allItems = orderItemMapper.selectList(itemWrapper);
                itemsMap = allItems.stream().collect(Collectors.groupingBy(ShopOrderItem::getOrderId));

                List<Long> addrIds = orderPage.getRecords().stream()
                        .map(ShopOrder::getReceiverAddressId)
                        .filter(id -> id != null).collect(Collectors.toList());
                if (addrIds.isEmpty()) {
                    addressesMap = Collections.emptyMap();
                } else {
                    List<UserAddress> allAddrs = userAddressMapper.selectBatchIds(addrIds);
                    addressesMap = allAddrs.stream().collect(Collectors.toMap(UserAddress::getId, addr -> addr));
                }
            }

            IPage<AdminOrderResponseDTO> result = orderPage.convert(order -> {
                AdminOrderResponseDTO dto = new AdminOrderResponseDTO();
                enrichOrderDto(dto, order,
                        itemsMap.getOrDefault(order.getId(), Collections.emptyList()),
                        addressesMap.get(order.getReceiverAddressId()));
                return dto;
            });
            return Result.success(result);
        } catch (Exception e) {
            log.error("查询订单列表失败", e);
            return Result.error("查询失败：" + e.getMessage());
        }
    }

    /**
     * 根据ID查询订单详情
     */
    @GetMapping("/{id}")
    public Result<AdminOrderResponseDTO> getOrderById(@PathVariable Long id) {
        try {
            ShopOrder order = orderMapper.selectById(id);
            if (order == null) return Result.error("订单不存在");

            var itemWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ShopOrderItem>();
            itemWrapper.eq(ShopOrderItem::getOrderId, id);
            List<ShopOrderItem> items = orderItemMapper.selectList(itemWrapper);

            UserAddress addr = null;
            if (order.getReceiverAddressId() != null) {
                addr = userAddressMapper.selectById(order.getReceiverAddressId());
            }

            AdminOrderResponseDTO dto = new AdminOrderResponseDTO();
            enrichOrderDto(dto, order, items, addr);
            return Result.success(dto);
        } catch (Exception e) {
            log.error("查询订单详情失败 id={}", id, e);
            return Result.error("查询失败：" + e.getMessage());
        }
    }

    /**
     * 订单发货
     */
    @PutMapping("/{id}/ship")
    public Result<Void> shipOrder(@PathVariable Long id, @RequestParam String logisticsNo) {
        try {
            ShopOrder order = orderMapper.selectById(id);
            if (order == null) return Result.error("订单不存在");
            if (order.getStatus() != 1) return Result.error("只有已支付的订单才能发货");
            order.setStatus(2);
            order.setLogisticsNo(logisticsNo);
            order.setUpdateTime(java.time.LocalDateTime.now());
            orderMapper.updateById(order);
            return Result.success("发货成功", null);
        } catch (Exception e) {
            log.error("发货失败 orderId={}", id, e);
            return Result.error("发货失败：" + e.getMessage());
        }
    }
}
