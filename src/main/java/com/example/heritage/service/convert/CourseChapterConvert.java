package com.example.heritage.service.convert;

import com.example.heritage.dto.response.CourseChapterResponseDTO;
import com.example.heritage.entity.CourseChapter;

public class CourseChapterConvert {
    public static CourseChapterResponseDTO entityToResponse(CourseChapter chapter) {
        CourseChapterResponseDTO response = new CourseChapterResponseDTO();
        response.setId(chapter.getId());
        response.setCourseId(chapter.getCourseId());
        response.setTitle(chapter.getTitle());
        response.setContent(chapter.getContent());
        response.setSort(chapter.getSort());
        // videoFiles字段由Service层填充
        return response;
    }
}
