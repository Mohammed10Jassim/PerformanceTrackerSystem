package com.pt.PerformanceTracker.organization.designation.dto.requestDto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateDesignationRequestDto
{
    @NotBlank(message = "Designation name is required.")
    @Size(max = 150)
    private String designationName;

    @Size(max = 500)
    private String description;

}
