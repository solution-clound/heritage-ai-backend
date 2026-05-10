package com.example.heritage.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.heritage.dto.response.CourseChapterResponseDTO;
import com.example.heritage.dto.response.CourseDetailResponseDTO;
import com.example.heritage.dto.response.CourseResponseDTO;
import com.example.heritage.entity.Course;
import com.example.heritage.entity.CourseChapter;
import com.example.heritage.entity.SysFileInfo;
import com.example.heritage.exception.BusinessException;
import com.example.heritage.mapper.CourseChapterMapper;
import com.example.heritage.mapper.CourseMapper;
import com.example.heritage.mapper.SysFileInfoMapper;
import com.example.heritage.service.convert.CourseChapterConvert;
import com.example.heritage.service.convert.CourseConvert;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class CourseService {
    @Resource
    private CourseMapper courseMapper;

    @Resource
    private CourseChapterMapper courseChapterMapper;

    @Resource
    private SysFileInfoMapper sysFileInfoMapper;
    @Resource
    private FileServe fileService;
    public Page<CourseResponseDTO> getCoursePage(Long current, Long size, String title, String level, Integer status) {
        Page<Course> page = new Page<>(current, size);
        LambdaQueryWrapper<Course> wrapper = new LambdaQueryWrapper<>();

        if (StrUtil.isNotBlank(title)) {
            wrapper.like(Course::getTitle, title);
        }
        if (StrUtil.isNotBlank(level)) {
            wrapper.eq(Course::getLevel, level);
        }
        if (status != null) {
            wrapper.eq(Course::getStatus, status);
        }

        // 按创建时间倒序
        wrapper.orderByDesc(Course::getCreateTime);
        Page<Course> coursePage =courseMapper.selectPage(page,wrapper);
        List<CourseResponseDTO> responseDTOList=coursePage.getRecords().stream().map(
                course -> {
                    CourseResponseDTO dto= CourseConvert.entityToResponse(course);

                    if (course.getCoverFileId()!=null)
                    {
                        SysFileInfo coverFile=sysFileInfoMapper.selectById(course.getCoverFileId());
                        if (coverFile != null) {
                            dto.setCoverFilePath(coverFile.getFilePath());
                        }
                    }
                    LambdaQueryWrapper<CourseChapter> chapterWrapper = new LambdaQueryWrapper<>();
                    chapterWrapper.eq(CourseChapter::getCourseId, course.getId());
                    Long chapterCount = courseChapterMapper.selectCount(chapterWrapper);
                    dto.setChapterCount(chapterCount);
                    return dto;
                }
        ).collect(Collectors.toList());
        Page<CourseResponseDTO> responsePage = new Page<>(coursePage.getCurrent(), coursePage.getSize(), coursePage.getTotal());
        responsePage.setRecords(responseDTOList);
        return responsePage;
    }

    public CourseDetailResponseDTO getCourseById(String courseId) {
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new BusinessException("课程不存在");
        }
        CourseDetailResponseDTO response = CourseConvert.entityToDetailResponse(course);
        //查询文件封面路径
        if (course.getCoverFileId()!=null)
        {
            SysFileInfo coverFile=sysFileInfoMapper.selectById(course.getCoverFileId());
            if (coverFile != null) {
                response.setCoverFilePath(coverFile.getFilePath());
            }
        }
        LambdaQueryWrapper<CourseChapter> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CourseChapter::getCourseId,courseId);
        wrapper.orderByDesc(CourseChapter::getSort);
        List<CourseChapter> chapters=courseChapterMapper.selectList(wrapper);
        List<CourseChapterResponseDTO> chapterDTOs=chapters.stream()
                .map(
                        courseChapter -> {
                            CourseChapterResponseDTO dto= CourseChapterConvert.entityToResponse(courseChapter);
                            dto.setVideoFiles(fileService.getFilesByBusinessField("COURSE_CHAPTER",
                                    String.valueOf(courseChapter.getId()),
                                    "video"));

                            return dto;
                        }

                ).collect(Collectors.toList());
        response.setChapters(chapterDTOs);
        return response;
    }
    
    /**
     * 获取总课程数
     */
    public long getTotalCount() {
        return courseMapper.selectCount(null);
    }

    /**
     * 根据关键词搜索课程
     *
     * @param keyword 搜索关键词（支持课程标题等模糊搜索）
     * @param limit 返回数量限制
     * @return 匹配的课程列表
     */
    public List<CourseResponseDTO> searchByKeyword(String keyword, Integer limit) {
        if (!StrUtil.isNotBlank(keyword)) {
            return List.of();
        }
        LambdaQueryWrapper<Course> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(Course::getTitle, keyword)
                .orderByDesc(Course::getCreateTime)
                .last("LIMIT " + limit);

        List<Course> courses = courseMapper.selectList(wrapper);
        return courses.stream()
                .map(course -> {
                    CourseResponseDTO dto = CourseConvert.entityToResponse(course);
                    if (course.getCoverFileId() != null) {
                        SysFileInfo coverFile = sysFileInfoMapper.selectById(course.getCoverFileId());
                        if (coverFile != null) {
                            dto.setCoverFilePath(coverFile.getFilePath());
                        }
                    }
                    LambdaQueryWrapper<CourseChapter> chapterWrapper = new LambdaQueryWrapper<>();
                    chapterWrapper.eq(CourseChapter::getCourseId, course.getId());
                    Long chapterCount = courseChapterMapper.selectCount(chapterWrapper);
                    dto.setChapterCount(chapterCount);
                    return dto;
                })
                .collect(Collectors.toList());
    }
}
