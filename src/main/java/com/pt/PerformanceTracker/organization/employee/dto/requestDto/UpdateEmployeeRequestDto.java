package com.pt.PerformanceTracker.organization.employee.dto.requestDto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.Set;

@Getter
@Setter
public class UpdateEmployeeRequestDto
{

    @NotBlank(message = "First name is required.")
    @Size(max = 100, message = "First name cannot exceed 100 characters.")
    private String firstName;

    @NotBlank(message = "Last name is required.")
    @Size(max = 100, message = "Last name cannot exceed 100 characters.")
    private String lastName;

    /* Omitted or null keeps the stored number; an empty string clears it. */
    @Pattern(regexp = PhoneFormat.REGEX, message = PhoneFormat.MESSAGE)
    private String phone;

    private LocalDate joiningDate;

    @NotEmpty(message = "At least one designation is required.")
    private Set<Long> departmentDesignationIds;
}