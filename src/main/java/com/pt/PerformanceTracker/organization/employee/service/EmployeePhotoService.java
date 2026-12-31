package com.pt.PerformanceTracker.organization.employee.service;

import com.pt.PerformanceTracker.organization.employee.dto.responseDto.EmployeeResponseDto;
import com.pt.PerformanceTracker.organization.employee.photo.Photo;
import org.springframework.web.multipart.MultipartFile;

public interface EmployeePhotoService
{

    Photo getPhoto(Long employeeId);

    EmployeeResponseDto savePhoto(Long employeeId, MultipartFile file);

    void deletePhoto(Long employeeId);

    EmployeeResponseDto saveOwnPhoto(MultipartFile file);

    void deleteOwnPhoto();
}
