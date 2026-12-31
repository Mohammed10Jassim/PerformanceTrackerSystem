package com.pt.PerformanceTracker.organization.employee.dto.requestDto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

/** The only field employees may change on their own record. An empty string clears the number. */
@Getter
@Setter
public class UpdatePhoneRequestDto
{

    @NotNull(message = "Phone is required.")
    @Pattern(regexp = PhoneFormat.REGEX, message = PhoneFormat.MESSAGE)
    private String phone;
}
