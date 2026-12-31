package com.pt.PerformanceTracker.organization.designation.dto.requestDto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Partial update: a null field is left unchanged. */
public record PatchDesignationRequestDto(

        @Pattern(regexp = "(?s).*\\S.*", message = "Designation name cannot be blank.")
        @Size(max = 150)
        String designationName,

        @Size(max = 500)
        String description
) {
}
