package com.example.heritage.service;


import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.dto.command.HeritageItemCreateCommandDTO;
import com.example.heritage.dto.query.HeritageItemListQueryDTO;
import com.example.heritage.dto.response.HeritageItemDetailResponseDTO;
import com.example.heritage.entity.HeritageItem;
import com.example.heritage.entity.SysFileInfo;
import com.example.heritage.entity.User;
import com.example.heritage.enums.HeritageItemStatus;
import com.example.heritage.exception.BusinessException;
import com.example.heritage.exception.ServiceException;
import com.example.heritage.mapper.HeritageItemMapper;
import com.example.heritage.mapper.SysFileInfoMapper;
import com.example.heritage.mapper.UserMapper;
import com.example.heritage.service.convert.HeritageItemConvert;
import com.example.heritage.util.JwtTokenUtils;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;


import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class HeritageItemService {
    @Resource
    HeritageItemMapper heritageItemMapper;
    @Resource UserMapper userMapper;
    @Resource SysFileInfoMapper sysFileInfoMapper;
    public Page<HeritageItemDetailResponseDTO> getHeritageItemPage(HeritageItemListQueryDTO queryDTO) {
//        Page<HeritageItem> page = new Page<>(queryDTO.getCurrentPage(), queryDTO.getSize());
//        Page<HeritageItem> itemPage=heritageItemMapper.selectPageWithConditions(page,queryDTO);
//        Page<HeritageItemDetailResponseDTO> resultPage=new Page<>(itemPage.getCurrent(),itemPage.getSize(),itemPage.getTotal());
//        List<HeritageItemDetailResponseDTO> records=itemPage.getRecords().stream().map(HeritageItemConvert::entityToDetailResponse)
//                .collect(Collectors.toList());
//        resultPage.setRecords(records);
//        return resultPage;
//
        try {
            Page<HeritageItem> page = new Page<>(queryDTO.getCurrentPage(), queryDTO.getSize());
            Page<HeritageItem> itemPage = heritageItemMapper.selectPageWithConditions(page, queryDTO);

            // 转换为响应DTO
            Page<HeritageItemDetailResponseDTO> resultPage = new Page<>(
                    itemPage.getCurrent(), itemPage.getSize(), itemPage.getTotal());

            List<HeritageItemDetailResponseDTO> records = itemPage.getRecords().stream()
                    .map(HeritageItemConvert::entityToDetailResponse)
                    .collect(Collectors.toList());
            //填充图片及传承人信息
            fillItemInfoBatch(records);

            resultPage.setRecords(records);
            return resultPage;

        } catch (Exception e) {
            log.error("查询作品列表失败", e);
            throw new ServiceException("查询失败，请稍后重试");
        }
    }

    private void fillItemInfoBatch(List<HeritageItemDetailResponseDTO> records) {
   //判断是否为空
        if(records==null||records.isEmpty())
        {
            return;
        }
        //填充创建人信息
        List<String> creatorIds = records.stream().map(HeritageItemDetailResponseDTO::getCreatorId)
                .filter(StringUtils::hasText)
                .distinct()
                .collect(Collectors.toList());//list
        if(!creatorIds.isEmpty()) {
            LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.in(User::getId, creatorIds);
            List<User> users = userMapper.selectList(queryWrapper);
            Map<String, String> creatorNameMap = users.stream().collect(Collectors.toMap(
                    user -> String.valueOf(user.getId()),
                    User::getName,
                    (existing, replacement) -> existing
            ));
            HeritageItemConvert.fillCreatorInfoBatch(records,creatorNameMap);
        }
        List<String> itemIds = records.stream().map(HeritageItemDetailResponseDTO::getId)
                .filter(StringUtils::hasText)
                .collect(Collectors.toList());
        if (!itemIds.isEmpty())
        {
            LambdaQueryWrapper<SysFileInfo> wrapper = new LambdaQueryWrapper<>();
            wrapper.in(SysFileInfo::getBusinessId,itemIds)
                    .eq(SysFileInfo::getBusinessField,"cover")
                    .eq(SysFileInfo::getStatus,"1")
                    .eq(SysFileInfo::getBusinessType,"HERITAGE_ITEM")
                    .orderByDesc(SysFileInfo::getCreateTime);
            List<SysFileInfo> coverFiles = sysFileInfoMapper.selectList(wrapper);
            Map<String, SysFileInfo> sysFileInfoMap = coverFiles.stream().collect(
                    Collectors.toMap(
                            SysFileInfo::getBusinessId,
                            file -> file,
                            (existing, replacement) -> existing.getCreateTime().isAfter(replacement.getCreateTime())
                                    ? existing : replacement
                    )
            );
                records.forEach(
                        responses-> {
                            SysFileInfo sysFileInfo = sysFileInfoMap.get(responses.getId());
                        if(sysFileInfo!=null )
                        {
                            responses.setCoverFileId(sysFileInfo.getId());
                            responses.setCoverImage(sysFileInfo.getFilePath());
                        }
                        }
                );
        }
    }



    public HeritageItemDetailResponseDTO getHeritageById(String itemId) {
       try {
           HeritageItem heritageItem = heritageItemMapper.selectById(itemId);
           if (heritageItem == null) {
               throw new BusinessException("该作品不存在");
           }
           HeritageItemDetailResponseDTO responseDTO = HeritageItemConvert.entityToDetailResponse(heritageItem);
           fillItemInfo(responseDTO);
           return responseDTO;
       }catch (BusinessException e) {
           throw e;
       }catch (Exception e){
           throw new ServiceException("查看作品失败请重试"+e.getMessage());
       }

    }

    private void fillItemInfo(HeritageItemDetailResponseDTO responseDTO) {
        //填充创建人信息
        if (responseDTO==null)
        {
            return;
        }
        User users = userMapper.selectById(responseDTO.getCreatorId());
        if (users != null) {
            responseDTO.setCreatorName(users.getName());
        }
        //填充封面信息
        // 填充封面信息 - 从 sys_file_info 表查询 business_field='cover' 的文件
        LambdaQueryWrapper<SysFileInfo> coverQuery = new LambdaQueryWrapper<>();
        coverQuery.eq(SysFileInfo::getBusinessType, "HERITAGE_ITEM")
                .eq(SysFileInfo::getBusinessId, responseDTO.getId())
                .eq(SysFileInfo::getBusinessField, "cover")
                .eq(SysFileInfo::getStatus, 1) // 只查询正常状态的文件
                .orderByDesc(SysFileInfo::getCreateTime) // 按创建时间倒序，取最新的封面
                .last("LIMIT 1");

        SysFileInfo coverFile = sysFileInfoMapper.selectOne(coverQuery);
        if (coverFile != null) {
            responseDTO.setCoverFileId(coverFile.getId());
            responseDTO.setCoverImage(coverFile.getFilePath());
        }

        // 填充媒体信息 - 直接从 sys_file_info 表查询 business_field='media' 的文件
        LambdaQueryWrapper<SysFileInfo> fileQuery = new LambdaQueryWrapper<>();
        fileQuery.eq(SysFileInfo::getBusinessType, "HERITAGE_ITEM")
                .eq(SysFileInfo::getBusinessId, responseDTO.getId())
                .eq(SysFileInfo::getBusinessField, "media")
                .eq(SysFileInfo::getStatus, 1) // 只查询正常状态的文件
                .orderByAsc(SysFileInfo::getCreateTime); // 按创建时间排序

        List<SysFileInfo> fileInfoList = sysFileInfoMapper.selectList(fileQuery);
        if (!fileInfoList.isEmpty()) {
            responseDTO.setMediaList(HeritageItemConvert.fileInfoListToMediaResponseList(fileInfoList));
        }
    }

    public List<HeritageItemDetailResponseDTO> searchItems(String keyword, Integer limit) {
        try {
            if (!StringUtils.hasText(keyword)) {
                return List.of();
            }
            List<HeritageItem> list = heritageItemMapper.searchByWord(keyword, limit);
            //将list转化为List<>
            List<HeritageItemDetailResponseDTO> result = list.stream().map(HeritageItemConvert::entityToDetailResponse).collect(
                    Collectors.toList());
            fillItemInfoBatch(result);
            return result;
        }catch (Exception e) {
            log.error("搜索作品失败: keyword={}", keyword, e);
            throw new ServiceException("搜索失败，请稍后重试");
        }
    }

    /**
     * 按类别查询非遗项目
     *
     * @param category 类别名称（如"手工艺"、"刺绣"、"陶瓷"等）
     * @param limit 返回数量限制
     * @return 匹配的非遗项目列表
     */
    public List<HeritageItemDetailResponseDTO> getByCategory(String category, Integer limit) {
        try {
            if (!StringUtils.hasText(category)) {
                return List.of();
            }
            LambdaQueryWrapper<HeritageItem> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.like(HeritageItem::getCategory, category)
                    .orderByDesc(HeritageItem::getCreateTime)
                    .last("LIMIT " + limit);
            List<HeritageItem> list = heritageItemMapper.selectList(queryWrapper);
            List<HeritageItemDetailResponseDTO> result = list.stream()
                    .map(HeritageItemConvert::entityToDetailResponse)
                    .collect(Collectors.toList());
            fillItemInfoBatch(result);
            return result;
        } catch (Exception e) {
            log.error("按类别查询作品失败: category={}", category, e);
            throw new ServiceException("搜索失败，请稍后重试");
        }
    }

    public HeritageItemDetailResponseDTO createHeritage(HeritageItemCreateCommandDTO createDTO) {

        try {
            // 获取当前用户ID
            String currentUserId = JwtTokenUtils.getCurrentUserIdAsString();
            if (!StringUtils.hasText(currentUserId)) {
                throw new BusinessException("用户未登录");
            }

            // 验证UUID是否提供（策略B要求）
            if (!StringUtils.hasText(createDTO.getId())) {
                throw new BusinessException("作品ID不能为空，请使用UUID预生成策略");
            }

            // 验证UUID是否已存在
            HeritageItem existingItem = heritageItemMapper.selectById(createDTO.getId());
            if (existingItem != null) {
                throw new BusinessException("作品ID已存在，请重新生成UUID");
            }

            // 验证状态
            if (createDTO.getStatus() != null && !HeritageItemStatus.isValidCode(createDTO.getStatus())) {
                throw new BusinessException("无效的作品状态");
            }

            // 创建作品实体
            HeritageItem item = HeritageItemConvert.createCommandToEntity(createDTO, currentUserId);
            heritageItemMapper.insert(item);

            // 记录创建日志，包含状态变更信息
            String statusChangeInfo = "";
            if (createDTO.getStatus() != null && !createDTO.getStatus().equals(item.getStatus())) {
                statusChangeInfo = String.format(" (状态从%d调整为%d)", createDTO.getStatus(), item.getStatus());
            }
            log.info("非遗作品创建成功: id={}, title={}, creator={}, status={}{}",
                    item.getId(), item.getTitle(), currentUserId, item.getStatus(), statusChangeInfo);

            // 查询并返回详情
            return getHeritageItemById(item.getId());

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("非遗作品创建失败", e);
            throw new ServiceException("作品创建失败，请稍后重试");
        }
    }

    private HeritageItemDetailResponseDTO getHeritageItemById(String itemId) {
        try {
            log.info("查询作品详情: itemId={}", itemId);
            HeritageItem item = heritageItemMapper.selectById(itemId);
            if (item != null) {
                log.info("查询到作品: id={}, title={}", item.getId(), item.getTitle());
            }
            if (item == null) {
                throw new BusinessException("作品不存在");
            }

            HeritageItemDetailResponseDTO response = HeritageItemConvert.entityToDetailResponse(item);

            // 填充关联信息
            fillItemInfo(response);

            return response;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("查询作品详情失败: itemId={}", itemId, e);
            throw new ServiceException("查询失败，请稍后重试");
        }
    }

    public void deleteHeritageItem(String itemId) {
       try {
           HeritageItem item = heritageItemMapper.selectById(itemId);
           if (item == null) {
               throw new BusinessException("作品不存在");
           }

           // 权限检查：只有创建人或管理员可以删除
           String currentUserId = JwtTokenUtils.getCurrentUserIdAsString();
           if (!item.getCreatorId().equals(currentUserId) && !JwtTokenUtils.isAdmin()) {
               throw new BusinessException("无权限删除此作品");
           }

           // 状态检查：只有草稿和下架状态可以删除
           HeritageItemStatus currentStatus = HeritageItemStatus.fromCode(item.getStatus());
           if (currentStatus != null && !currentStatus.canDelete()) {
               throw new BusinessException("当前状态不允许删除");
           }
           heritageItemMapper.deleteById(itemId);
       }catch (BusinessException e){
           throw e;

       }catch (Exception e){
           throw new ServiceException("删除失败,请重试"+e.getMessage());
       }
    }

    public void publishHeritageItem(String itemId) {
        try {
            HeritageItem item = heritageItemMapper.selectById(itemId);
            if (item == null) {
                throw new BusinessException("作品不存在");
            }

            // 权限检查：只有创建人或管理员可以删除
            String currentUserId = JwtTokenUtils.getCurrentUserIdAsString();
            if ( !JwtTokenUtils.isAdmin()) {
                throw new BusinessException("无权限发布此作品");
            }

            // 状态检查：只有审核状态可以删除
            HeritageItemStatus currentStatus = HeritageItemStatus.fromCode(item.getStatus());
            if (currentStatus != null && !currentStatus.canPublish()) {
                throw new BusinessException("当前状态不允许删除");
            }
            item.setStatus(HeritageItemStatus.PUBLISHED.getCode());
            item.setPublishTime(LocalDateTime.now());
            heritageItemMapper.updateById(item);
        }catch (BusinessException e){
            throw e;
        }catch (Exception e){
            throw new ServiceException("发布失败,请重试"+e.getMessage());
        }
    }

    public void offlineHeritageItem(String itemId) {
        try {

            HeritageItem item = heritageItemMapper.selectById(itemId);
            if (item == null) {
                throw new BusinessException("作品不存在");
            }

            // 权限检查：只有创建人或管理员可以删除
            String currentUserId = JwtTokenUtils.getCurrentUserIdAsString();
            if ( !JwtTokenUtils.isAdmin()) {
                throw new BusinessException("无权限发布此作品");
            }

            // 状态检查：只有发布状态可以删除
            HeritageItemStatus currentStatus = HeritageItemStatus.fromCode(item.getStatus());
            if (currentStatus != null && !currentStatus.canOffline()) {
                throw new BusinessException("当前状态不允许删除");
            }
         item.setStatus(HeritageItemStatus.OFFLINE.getCode());

            heritageItemMapper.updateById(item);
        }catch (BusinessException e){
            throw e;
        }catch (Exception e){
            throw new ServiceException("下架失败,请重试"+e.getMessage());
        }
    }
    
    /**
     * 获取总非遗项目数
     */
    public long getTotalCount() {
        return heritageItemMapper.selectCount(null);
    }
    
    /**
     * 获取非遗分类分布
     */
    public Map<String, Long> getCategoryDistribution() {
        // 这里需要根据实际的分类字段进行查询
        // 假设HeritageItem实体有category字段
        List<Map<String, Object>> result = heritageItemMapper.selectCategoryDistribution();
        
        Map<String, Long> distribution = new HashMap<>();
        for (Map<String, Object> item : result) {
            String category = (String) item.get("category");
            Long count = (Long) item.get("count");
            distribution.put(category, count);
        }
        
        return distribution;
    }
}

