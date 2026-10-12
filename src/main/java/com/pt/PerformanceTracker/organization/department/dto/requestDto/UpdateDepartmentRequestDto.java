package com.pt.PerformanceTracker.organization.department.dto.requestDto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateDepartmentRequestDto
{
    @NotBlank(message = "Department name is required.")
    @Size(max = 150, message = "Department name cannot exceed 150 characters.")
    private String departmentName;

    @Size(max = 500, message = "Description cannot exceed 500 characters.")
    private String description;
}
