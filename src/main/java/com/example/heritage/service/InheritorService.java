package com.example.heritage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.dto.response.InheritorDetailResponseDTO;
import com.example.heritage.dto.response.InheritorResponseDTO;
import com.example.heritage.entity.HeritageItem;
import com.example.heritage.entity.Inheritor;
import com.example.heritage.entity.InheritorItem;
import com.example.heritage.entity.SysFileInfo;
import com.example.heritage.mapper.HeritageItemMapper;
import com.example.heritage.mapper.InheritorItemMapper;
import com.example.heritage.mapper.InheritorMapper;
import com.example.heritage.mapper.SysFileInfoMapper;
import com.example.heritage.service.convert.InheritorConvert;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service

public class InheritorService {
    @Autowired
    InheritorMapper inheritorMapper;
    @Autowired
    SysFileInfoMapper sysFileInfoMapper;
    @Autowired
    InheritorItemMapper inheritorItemMapper;
    @Autowired
    HeritageItemMapper heritageItemMapper;
    public Page<InheritorResponseDTO> getInheritorPage(Long current, Long size, String name, String title, String region) {
        LambdaQueryWrapper<Inheritor> queryWrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(name))
        {
            queryWrapper.like(Inheritor::getName,name);
        }
        if (StringUtils.hasText(region))
        {
            queryWrapper.like(Inheritor::getRegion,region);
        }
        if (StringUtils.hasText(title))
        {
            queryWrapper.like(Inheritor::getTitle,title);
        }
        queryWrapper.orderByDesc(Inheritor::getCreateTime);
        Page<Inheritor> page = new Page<>(current, size);
        Page<Inheritor> inheritorPage = inheritorMapper.selectPage(page, queryWrapper);
        List<Inheritor> records = inheritorPage.getRecords();
        List<InheritorResponseDTO> result=records.stream().map(InheritorConvert::entityToResponse).collect(Collectors.toList());

        fillAvatarPathBatch(result);
        //转换DTO
        Page<InheritorResponseDTO> resultPage=new Page<>(inheritorPage.getCurrent(), inheritorPage.getSize(), inheritorPage.getTotal());
       ;
        resultPage.setRecords(result);
        return resultPage;
    }
    //填充头像图片
    private void fillAvatarPathBatch(List<InheritorResponseDTO> list) {

        List<Long> avatarFileIds =list.stream()
                .map(InheritorResponseDTO::getAvatarFileId)
                .filter(id -> id != null)
                .distinct()
                .collect(Collectors.toList());
        LambdaQueryWrapper<SysFileInfo> fileWrapper = new LambdaQueryWrapper<>();
        fileWrapper.in(SysFileInfo::getId,avatarFileIds);
        List<SysFileInfo> sysFileInfos = sysFileInfoMapper.selectList(fileWrapper);
        //将这样的数据变为一个map key为id value=图片地址
        Map<Long, String> map = sysFileInfos.stream().collect(
                Collectors.toMap(
                        SysFileInfo::getId,
                        SysFileInfo::getFilePath,
                        (existing, replacement) -> existing
                )
        );
        InheritorConvert.fillAvatarPathBatch(list,map);

    }

    public InheritorDetailResponseDTO getInheritorById(String inheritorId) {
        Inheritor inheritor = inheritorMapper.selectById(inheritorId);
        InheritorDetailResponseDTO response= InheritorConvert.entityToDetailResponse(inheritor);
        //填充关联信息
        fillInheritorInfo(response);
        return response;
    }

    private void fillInheritorInfo(InheritorDetailResponseDTO responseDTO) {
        if(responseDTO.getAvatarFileId()!=null)
        {
          SysFileInfo sysFileInfo=sysFileInfoMapper.selectById(responseDTO.getAvatarFileId());
          if (sysFileInfo!=null)
          {
              responseDTO.setAvatarPath(sysFileInfo.getFilePath());
          }
        }
        //关联作品信息
        List<HeritageItem> relatedItems= getRelatedItems(responseDTO.getId());
        responseDTO.setHeritageItems(InheritorConvert.heritageItemListToInheritorItemResponseList(relatedItems));

    }

    private List<HeritageItem> getRelatedItems(String inheritorId) {
            //根据传承人id 查询关联表
        LambdaQueryWrapper<InheritorItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InheritorItem::getInheritorId,inheritorId);
        List<InheritorItem> relations= inheritorItemMapper.selectList(wrapper);
        if (relations.isEmpty())
        {
            return List.of();
        }
        //根据作品id 查询作品详情
        // 查询作品详情
        List<String> itemIds = relations.stream()
                .map(InheritorItem::getItemId)
                .collect(Collectors.toList());

        LambdaQueryWrapper<HeritageItem> itemWrapper = new LambdaQueryWrapper<>();
        itemWrapper.in(HeritageItem::getId, itemIds)
                .orderByDesc(HeritageItem::getCreateTime);

        return heritageItemMapper.selectList(itemWrapper);
    }
    
    /**
     * 获取总传承人数量
     */
    public long getTotalCount() {
        return inheritorMapper.selectCount(null);
    }

    /**
     * 根据关键词搜索传承人
     *
     * @param keyword 搜索关键词（支持姓名、职称、地域等模糊搜索）
     * @param limit 返回数量限制
     * @return 匹配的传承人列表
     */
    public List<InheritorResponseDTO> searchByKeyword(String keyword, Integer limit) {
        if (!StringUtils.hasText(keyword)) {
            return List.of();
        }
        LambdaQueryWrapper<Inheritor> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.and(wrapper -> wrapper
                .like(Inheritor::getName, keyword)
                .or()
                .like(Inheritor::getTitle, keyword)
                .or()
                .like(Inheritor::getRegion, keyword)
        );
        queryWrapper.orderByDesc(Inheritor::getCreateTime)
                .last("LIMIT " + limit);

        List<Inheritor> list = inheritorMapper.selectList(queryWrapper);
        List<InheritorResponseDTO> result = list.stream()
                .map(InheritorConvert::entityToResponse)
                .collect(Collectors.toList());
        fillAvatarPathBatch(result);
        return result;
    }
}
