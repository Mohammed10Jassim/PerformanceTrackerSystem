package com.pt.PerformanceTracker.performance.kpaEmployee.mapper;

import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.performance.kpaEmployee.dto.ProjectKpaEmployeeCreateRequest;
import com.pt.PerformanceTracker.performance.kpaEmployee.dto.ProjectKpaEmployeeResponse;
import com.pt.PerformanceTracker.performance.kpaEmployee.entity.ProjectKpaEmployeeEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface ProjectKpaEmployeeMapper
{
    @Mapping(target = "projectKpa", ignore = true)
    @Mapping(target = "employee", ignore = true)
    ProjectKpaEmployeeEntity toEntity(ProjectKpaEmployeeCreateRequest request);

    @Mapping(target = "projectKpaId", source = "projectKpa.id")
    @Mapping(target = "employeeId", source = "employee.id")
    @Mapping(target = "employeeCode", source = "employee.employeeCode")
    @Mapping(target = "employeeName", source = "employee", qualifiedByName = "fullName")
    @Mapping(target = "projectKpaName", source = "projectKpa.kpaName")
    @Mapping(target = "projectKraId", source = "projectKpa.projectKra.id")
    @Mapping(target = "projectKraName", source = "projectKpa.projectKra.kraName")
    @Mapping(target = "projectId", source = "projectKpa.projectKra.projectDepartment.project.id")
    @Mapping(target = "projectName", source = "projectKpa.projectKra.projectDepartment.project.projectName")
    @Mapping(target = "departmentId", source = "projectKpa.projectKra.projectDepartment.department.id")
    @Mapping(target = "departmentName", source = "projectKpa.projectKra.projectDepartment.department.departmentName")
    ProjectKpaEmployeeResponse toResponse(ProjectKpaEmployeeEntity entity);

    @Named("fullName")
    default String fullName(EmployeeEntity employee)
    {
        return employee == null ? null : employee.getFirstName() + " " + employee.getLastName();
    }
}