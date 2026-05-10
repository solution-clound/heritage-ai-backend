package com.example.heritage.mapper;


import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.heritage.entity.CourseChapter;
import org.apache.ibatis.annotations.Mapper;

/**
 * 课程章节数据访问接口
 * @author system
 */
@Mapper
public interface CourseChapterMapper extends BaseMapper<CourseChapter> {
}