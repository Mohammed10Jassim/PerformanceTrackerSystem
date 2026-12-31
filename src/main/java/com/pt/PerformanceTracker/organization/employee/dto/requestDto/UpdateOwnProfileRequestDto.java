package com.pt.PerformanceTracker.organization.employee.dto.requestDto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The personal details anyone may change on their own record. A null field is left unchanged. */
public record UpdateOwnProfileRequestDto(

        @Pattern(regexp = "(?s).*\\S.*", message = "First name cannot be blank.")
        @Size(max = 100, message = "First name cannot exceed 100 characters.")
        String firstName,

        /* An empty string is allowed: some employees have a single name. */
        @Size(max = 100, message = "Last name cannot exceed 100 characters.")
        String lastName,

        /* An empty string clears the number. */
        @Pattern(regexp = PhoneFormat.REGEX, message = PhoneFormat.MESSAGE)
        String phone
) {
}
