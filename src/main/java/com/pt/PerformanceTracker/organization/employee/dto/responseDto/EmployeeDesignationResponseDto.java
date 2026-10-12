package com.pt.PerformanceTracker.organization.employee.dto.responseDto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class EmployeeDesignationResponseDto
{
    private Long id;
    private String designationName;
}