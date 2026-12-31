package com.pt.PerformanceTracker.organization.projects.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ProjectUpdateRequest(

        @Pattern(regexp = "(?s).*\\S.*", message = "Project name cannot be blank.")
        @Size(max = 150, message = "Project name cannot exceed 150 characters.")
        String projectName,

        @Size(max = 1000)
        String description,

        LocalDate startDate,

        LocalDate endDate
) {
}