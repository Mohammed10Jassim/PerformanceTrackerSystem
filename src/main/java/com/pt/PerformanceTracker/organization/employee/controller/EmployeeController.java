package com.pt.PerformanceTracker.organization.employee.controller;

import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import com.pt.PerformanceTracker.common.response.ApiResponse;
import com.pt.PerformanceTracker.organization.employee.dto.requestDto.UpdateOwnProfileRequestDto;
import com.pt.PerformanceTracker.organization.employee.dto.requestDto.PatchEmployeeRequestDto;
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
    public ResponseEntity<ApiResponse<EmployeeResponseDto>> createEmployee(@Valid @RequestBody CreateEmployeeRequestDto request)
    {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponseBuilder.created(ApiMessages.EMPLOYEE_CREATED, employeeService.createEmployee(request)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping("/{employeeId}")
    public ResponseEntity<ApiResponse<EmployeeResponseDto>> getEmployeeById(@PathVariable Long employeeId)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_FETCHED, employeeService.getEmployeeById(employeeId)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping
    public ResponseEntity<ApiResponse<Page<EmployeeResponseDto>>> getEmployees(@RequestParam(required = false) Long employeeCode, @RequestParam(required = false) Long departmentId, @RequestParam(required = false) Long designationId, @RequestParam(required = false) String search, @RequestParam(defaultValue = "false") boolean activeOnly, @ParameterObject Pageable pageable)
    {

        Page<EmployeeResponseDto> employees = employeeService.getEmployees(employeeCode, departmentId, designationId, search, activeOnly, pageable);
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEES_FETCHED, employees));
    }
    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PutMapping("/update/{employeeId}")
    public ResponseEntity<ApiResponse<EmployeeResponseDto>> updateEmployee(@PathVariable Long employeeId, @Valid @RequestBody UpdateEmployeeRequestDto request)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_UPDATED, employeeService.updateEmployee(employeeId, request)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @PatchMapping("/me/phone")
    public ResponseEntity<ApiResponse<EmployeeResponseDto>> updateOwnPhone(@Valid @RequestBody UpdatePhoneRequestDto request)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_PHONE_UPDATED, employeeService.updateOwnPhone(request)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PatchMapping("/activate/{employeeId}")
    public ResponseEntity<ApiResponse<EmployeeResponseDto>> activateEmployee(@PathVariable Long employeeId)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_ACTIVATED, employeeService.activateEmployee(employeeId)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PatchMapping("/deactivate/{employeeId}")
    public ResponseEntity<ApiResponse<EmployeeResponseDto>> deactivateEmployee(@PathVariable Long employeeId)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_DEACTIVATED, employeeService.deactivateEmployee(employeeId)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @Operation(summary = "My own employee record")
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<EmployeeResponseDto>> getOwnProfile()
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_FETCHED, employeeService.getOwnProfile()));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @Operation(summary = "Update my own first name, last name or phone", description = "Only the sent fields change; any other field is ignored.")
    @PatchMapping("/me")
    public ResponseEntity<ApiResponse<EmployeeResponseDto>> updateOwnProfile(@Valid @RequestBody UpdateOwnProfileRequestDto request)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_UPDATED, employeeService.updateOwnProfile(request)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @Operation(summary = "Update only the sent fields", description = "MANAGER: employees of the own department only.")
    @PatchMapping("/update/{employeeId}")
    public ResponseEntity<ApiResponse<EmployeeResponseDto>> patchEmployee(@PathVariable Long employeeId, @Valid @RequestBody PatchEmployeeRequestDto request)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_UPDATED, employeeService.patchEmployee(employeeId, request)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @Operation(summary = "Permanently delete an employee", description = "Removes the row from the database. Returns 409 while the employee has a user account or KPA assignments.")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id)
    {
        employeeService.deleteEmployee(id);
        return ResponseEntity.noContent().build();
    }
}
