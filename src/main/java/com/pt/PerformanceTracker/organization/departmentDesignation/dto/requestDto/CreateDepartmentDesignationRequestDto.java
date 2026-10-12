package com.pt.PerformanceTracker.organization.departmentDesignation.dto.requestDto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateDepartmentDesignationRequestDto
{
    @NotNull(message="Department Id is required.")
    private Long departmentId;

    @NotNull(message = "Designation Id is required.")
    private Long designationId;
}
