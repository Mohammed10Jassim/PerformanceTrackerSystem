package com.pt.PerformanceTracker.organization.employee.dto.requestDto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.Set;

@Getter
@Setter
public class CreateEmployeeRequestDto
{

    @NotNull(message = "Employee code is required.")
    private Long employeeCode;

    @NotBlank(message = "First name is required.")
    @Size(max = 100, message = "First name cannot exceed 100 characters.")
    private String firstName;


    @Size(max = 100, message = "Last name cannot exceed 100 characters.")
    private String lastName;

    @NotBlank(message = "Email is required.")
    @Email(message = "Please provide a valid email address.")
    @Size(max = 150, message = "Email cannot exceed 150 characters.")
    private String email;

    @Pattern(regexp = PhoneFormat.REGEX, message = PhoneFormat.MESSAGE)
    private String phone;

    private LocalDate joiningDate;

    @NotEmpty(message = "At least one designation is required.")
    private Set<Long> departmentDesignationIds;
}