package com.pt.PerformanceTracker.organization.employee.dto.responseDto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

@Getter
@Setter
@Builder
public class EmployeeResponseDto
{

    private Long id;
    private Long employeeCode;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private LocalDate joiningDate;
    private EmployeeDepartmentResponseDto department;
    private Set<EmployeeDesignationResponseDto> designations;
    private Boolean active;
    private Boolean hasPhoto;
    private LocalDateTime photoUpdatedAt;
}