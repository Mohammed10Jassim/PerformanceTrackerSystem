package com.pt.PerformanceTracker.performance.kpa.mapper;

import com.pt.PerformanceTracker.performance.kpa.dto.ProjectKpaCreateRequest;
import com.pt.PerformanceTracker.performance.kpa.dto.ProjectKpaResponse;
import com.pt.PerformanceTracker.performance.kpa.dto.ProjectKpaUpdateRequest;
import com.pt.PerformanceTracker.performance.kpa.entity.ProjectKpaEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(
        componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE
)
public interface ProjectKpaMapper
{

    @Mapping(target = "projectKraId", source = "projectKra.id")
    @Mapping(target = "projectKraName", source = "projectKra.kraName")
    @Mapping(target = "projectId", source = "projectKra.projectDepartment.project.id")
    @Mapping(target = "projectName", source = "projectKra.projectDepartment.project.projectName")
    @Mapping(target = "departmentId", source = "projectKra.projectDepartment.department.id")
    @Mapping(target = "departmentName", source = "projectKra.projectDepartment.department.departmentName")
    ProjectKpaResponse toResponse(ProjectKpaEntity entity);


    @Mapping(target = "projectKra", ignore = true)
    ProjectKpaEntity toEntity(ProjectKpaCreateRequest request);

    @Mapping(target = "projectKra", ignore = true)
    void updateEntity(ProjectKpaUpdateRequest request, @MappingTarget ProjectKpaEntity entity);
}