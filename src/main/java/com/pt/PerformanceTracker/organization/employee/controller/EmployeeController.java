package com.pt.PerformanceTracker.organization.employee.controller;

import com.pt.PerformanceTracker.common.constants.ApiMessages;
import com.pt.PerformanceTracker.common.response.ApiResponseBuilder;
import com.pt.PerformanceTracker.organization.employee.dto.requestDto.CreateEmployeeRequestDto;
import com.pt.PerformanceTracker.organization.employee.dto.requestDto.UpdateEmployeeRequestDto;
import com.pt.PerformanceTracker.organization.employee.dto.requestDto.UpdatePhoneRequestDto;
import com.pt.PerformanceTracker.organization.employee.dto.responseDto.EmployeeResponseDto;
import com.pt.PerformanceTracker.organization.employee.service.EmployeeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PostMapping("/create")
    public ResponseEntity<?> createEmployee(@Valid @RequestBody CreateEmployeeRequestDto request)
    {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponseBuilder.created(ApiMessages.EMPLOYEE_CREATED, employeeService.createEmployee(request)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping("/{employeeId}")
    public ResponseEntity<?> getEmployeeById(@PathVariable Long employeeId)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_FETCHED, employeeService.getEmployeeById(employeeId)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping
    public ResponseEntity<?> getEmployees(@RequestParam(required = false) Long employeeCode, @RequestParam(required = false) Long departmentId, @RequestParam(required = false) Long designationId, @RequestParam(required = false) String search, @RequestParam(defaultValue = "false") boolean activeOnly, Pageable pageable)
    {

        Page<EmployeeResponseDto> employees = employeeService.getEmployees(employeeCode, departmentId, designationId, search, activeOnly, pageable);
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEES_FETCHED, employees));
    }
    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PutMapping("/update/{employeeId}")
    public ResponseEntity<?> updateEmployee(@PathVariable Long employeeId, @Valid @RequestBody UpdateEmployeeRequestDto request)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_UPDATED, employeeService.updateEmployee(employeeId, request)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @PatchMapping("/me/phone")
    public ResponseEntity<?> updateOwnPhone(@Valid @RequestBody UpdatePhoneRequestDto request)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_PHONE_UPDATED, employeeService.updateOwnPhone(request)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PatchMapping("/activate/{employeeId}")
    public ResponseEntity<?> activateEmployee(@PathVariable Long employeeId)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_ACTIVATED, employeeService.activateEmployee(employeeId)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PatchMapping("/deactivate/{employeeId}")
    public ResponseEntity<?> deactivateEmployee(@PathVariable Long employeeId)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_DEACTIVATED, employeeService.deactivateEmployee(employeeId)));
    }
}