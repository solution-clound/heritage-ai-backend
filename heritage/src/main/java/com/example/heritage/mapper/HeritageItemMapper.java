package com.example.heritage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.dto.query.HeritageItemListQueryDTO;
import com.example.heritage.entity.HeritageItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface HeritageItemMapper extends BaseMapper<HeritageItem> {
    Page<HeritageItem> selectPageWithConditions(Page<HeritageItem> page, @Param("query") HeritageItemListQueryDTO queryDTO);

    List<HeritageItem> searchByWord(@Param("keyword") String keyword, @Param("limit") Integer limit);
    
    List<Map<String, Object>> selectCategoryDistribution();
}
