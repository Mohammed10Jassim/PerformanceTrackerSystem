package com.pt.PerformanceTracker.organization.department.dto.responseDto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DepartmentResponseDto
{
    private Long id;

    private Long departmentCode;

    private String departmentName;

    private String description;

    private Boolean active;
}
