package com.example.heritage.service.convert;

import com.example.heritage.dto.response.CourseDetailResponseDTO;
import com.example.heritage.dto.response.CourseResponseDTO;
import com.example.heritage.entity.Course;

public class CourseConvert {
    public static CourseResponseDTO entityToResponse(Course course) {
        CourseResponseDTO response = new CourseResponseDTO();
        response.setId(course.getId());
        response.setTitle(course.getTitle());
        response.setLevel(course.getLevel());
        response.setStatus(course.getStatus());
        response.setStatusName(course.getStatusDisplayName());
        response.setCoverFileId(course.getCoverFileId());
        response.setCreateTime(course.getCreateTime());
        response.setUpdateTime(course.getUpdateTime());
        return response;
    }

    public static CourseDetailResponseDTO entityToDetailResponse(Course course) {
        CourseDetailResponseDTO response = new CourseDetailResponseDTO();
        response.setId(course.getId());
        response.setTitle(course.getTitle());
        response.setLevel(course.getLevel());
        response.setDescription(course.getDescription());
        response.setStatus(course.getStatus());
        response.setStatusName(course.getStatusDisplayName());
        response.setCoverFileId(course.getCoverFileId());
        response.setCreateTime(course.getCreateTime());
        response.setUpdateTime(course.getUpdateTime());
        return response;}
}
