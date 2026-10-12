package com.pt.PerformanceTracker.organization.designation.dto.requestDto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
public class CreateDesignationRequestDto
{
    @NotBlank(message = "Designation name is required.")
    @Size(max = 150)
    private String designationName;

    @Size(max = 500)
    private String description;

    private Set<Long> departmentIds = new HashSet<>();

}
