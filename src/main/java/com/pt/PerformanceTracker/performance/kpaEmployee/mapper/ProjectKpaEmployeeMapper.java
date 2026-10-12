package com.pt.PerformanceTracker.performance.kpaEmployee.mapper;

import com.pt.PerformanceTracker.performance.kpaEmployee.dto.ProjectKpaEmployeeCreateRequest;
import com.pt.PerformanceTracker.performance.kpaEmployee.dto.ProjectKpaEmployeeResponse;
import com.pt.PerformanceTracker.performance.kpaEmployee.entity.ProjectKpaEmployeeEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ProjectKpaEmployeeMapper
{
    @Mapping(target = "projectKpa", ignore = true)
    @Mapping(target = "employee", ignore = true)
    ProjectKpaEmployeeEntity toEntity(ProjectKpaEmployeeCreateRequest request);

    @Mapping(target = "projectKpaId", source = "projectKpa.id")
    @Mapping(target = "employeeId", source = "employee.id")
    ProjectKpaEmployeeResponse toResponse(ProjectKpaEmployeeEntity entity);
}