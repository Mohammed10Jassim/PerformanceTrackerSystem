package com.pt.PerformanceTracker.organization.department.dto.requestDto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Partial update: a null field is left unchanged. */
public record PatchDepartmentRequestDto(

        @Pattern(regexp = "(?s).*\\S.*", message = "Department name cannot be blank.")
        @Size(max = 150, message = "Department name cannot exceed 150 characters.")
        String departmentName,

        @Size(max = 500, message = "Description cannot exceed 500 characters.")
        String description
) {
}
