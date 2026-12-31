package com.pt.PerformanceTracker.organization.employee.dto.requestDto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.Set;

/** Partial update: a null field is left unchanged. */
public record PatchEmployeeRequestDto(

        @Pattern(regexp = "(?s).*\\S.*", message = "First name cannot be blank.")
        @Size(max = 100, message = "First name cannot exceed 100 characters.")
        String firstName,

        /* An empty string is allowed: some employees have a single name. */
        @Size(max = 100, message = "Last name cannot exceed 100 characters.")
        String lastName,

        /* An empty string clears the number. */
        @Pattern(regexp = PhoneFormat.REGEX, message = PhoneFormat.MESSAGE)
        String phone,

        LocalDate joiningDate,

        @Size(min = 1, message = "At least one designation is required.")
        Set<Long> departmentDesignationIds
) {
}
