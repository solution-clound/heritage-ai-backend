package com.example.heritage.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.common.Result;
import com.example.heritage.entity.ShopCategory;
import com.example.heritage.mapper.ShopCategoryMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/shop/category")
@Slf4j
public class ShopCategoryController {

    @Autowired
    private ShopCategoryMapper categoryMapper;

    @GetMapping("/page")
    public Result<Page<ShopCategory>> page(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String name) {
        try {
            Page<ShopCategory> page = new Page<>(current, size);
            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ShopCategory>();
            if (name != null && !name.isEmpty()) {
                wrapper.like(ShopCategory::getName, name);
            }
            wrapper.orderByDesc(ShopCategory::getCreateTime);
            return Result.success(categoryMapper.selectPage(page, wrapper));
        } catch (Exception e) {
            log.error("查询商品分类失败", e);
            return Result.error("查询失败：" + e.getMessage());
        }
    }

    @GetMapping("/list")
    public Result<?> list() {
        try {
            var list = categoryMapper.selectList(null);
            return Result.success(list);
        } catch (Exception e) {
            log.error("查询商品分类列表失败", e);
            return Result.error("查询失败：" + e.getMessage());
        }
    }

    @GetMapping("/list/enabled")
    public Result<?> listEnabled() {
        try {
            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ShopCategory>();
            wrapper.eq(ShopCategory::getStatus, 1).orderByAsc(ShopCategory::getCreateTime);
            var list = categoryMapper.selectList(wrapper);
            return Result.success(list);
        } catch (Exception e) {
            log.error("查询启用分类失败", e);
            return Result.error("查询失败：" + e.getMessage());
        }
    }
}
