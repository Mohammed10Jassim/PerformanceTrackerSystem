package com.pt.PerformanceTracker.organization.department.controller;

import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import com.pt.PerformanceTracker.common.response.ApiResponse;
import com.pt.PerformanceTracker.organization.department.dto.requestDto.PatchDepartmentRequestDto;
import com.pt.PerformanceTracker.common.constants.ApiMessages;
import com.pt.PerformanceTracker.common.response.ApiResponseBuilder;
import com.pt.PerformanceTracker.organization.department.dto.requestDto.CreateDepartmentRequestDto;
import com.pt.PerformanceTracker.organization.department.dto.requestDto.UpdateDepartmentRequestDto;
import com.pt.PerformanceTracker.organization.department.dto.responseDto.DepartmentResponseDto;
import com.pt.PerformanceTracker.organization.department.service.DepartmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/departments")
@RequiredArgsConstructor
public class DepartmentController
{
    private final DepartmentService departmentService;

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PostMapping("/create")
    public ResponseEntity<ApiResponse<DepartmentResponseDto>> createDepartment(@Valid @RequestBody CreateDepartmentRequestDto request) {

        DepartmentResponseDto response = departmentService.createDepartment(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponseBuilder.created(ApiMessages.DEPARTMENT_CREATED, response));

    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PutMapping("/update/{departmentId}")
    public ResponseEntity<ApiResponse<DepartmentResponseDto>> updateDepartment(@PathVariable Long departmentId, @Valid @RequestBody UpdateDepartmentRequestDto request)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.DEPARTMENT_UPDATED, departmentService.updateDepartment(departmentId, request)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping("/{departmentId}")
    public ResponseEntity<ApiResponse<DepartmentResponseDto>> getDepartmentById(@PathVariable Long departmentId)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.DEPARTMENT_FETCHED, departmentService.getDepartmentById(departmentId)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping
    public ResponseEntity<ApiResponse<List<DepartmentResponseDto>>> getAllDepartments(@RequestParam(defaultValue = "false") boolean activeOnly) {

        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.DEPARTMENTS_FETCHED, departmentService.getAllDepartments(activeOnly)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PatchMapping("/activate/{departmentId}")
    public ResponseEntity<ApiResponse<DepartmentResponseDto>> activateDepartment(@PathVariable Long departmentId)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.DEPARTMENT_ACTIVATED, departmentService.activateDepartment(departmentId)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PatchMapping("/deactivate/{departmentId}")
    public ResponseEntity<ApiResponse<DepartmentResponseDto>> deactivateDepartment(@PathVariable Long departmentId)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.DEPARTMENT_DEACTIVATED, departmentService.deactivateDepartment(departmentId)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @Operation(summary = "Update only the sent fields", description = "MANAGER: own department only.")
    @PatchMapping("/update/{departmentId}")
    public ResponseEntity<ApiResponse<DepartmentResponseDto>> patchDepartment(@PathVariable Long departmentId, @Valid @RequestBody PatchDepartmentRequestDto request)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.DEPARTMENT_UPDATED, departmentService.patchDepartment(departmentId, request)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @Operation(summary = "Permanently delete a department", description = "Removes the row from the database. Returns 409 while other records still use it.")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id)
    {
        departmentService.deleteDepartment(id);
        return ResponseEntity.noContent().build();
    }
}
