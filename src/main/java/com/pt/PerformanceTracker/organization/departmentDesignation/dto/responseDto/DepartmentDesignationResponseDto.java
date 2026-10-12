package com.pt.PerformanceTracker.organization.departmentDesignation.dto.responseDto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DepartmentDesignationResponseDto
{
    private Long id;

    private Long departmentId;

    private String departmentName;

    private Long designationId;

    private String designationName;

    private Boolean active;
}
