package com.pt.PerformanceTracker.organization.employee.dto.responseDto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class EmployeeDepartmentResponseDto
{
    private Long id;
    private Long departmentCode;
    private String departmentName;
}