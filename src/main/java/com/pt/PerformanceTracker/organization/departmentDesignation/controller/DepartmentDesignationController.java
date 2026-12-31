package com.pt.PerformanceTracker.organization.departmentDesignation.controller;


import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.data.domain.Page;
import com.pt.PerformanceTracker.common.response.ApiResponse;
import com.pt.PerformanceTracker.organization.departmentDesignation.dto.responseDto.DepartmentDesignationResponseDto;
import com.pt.PerformanceTracker.organization.departmentDesignation.dto.requestDto.UpdateDepartmentDesignationRequestDto;
import com.pt.PerformanceTracker.common.constants.ApiMessages;
import com.pt.PerformanceTracker.common.response.ApiResponseBuilder;
import com.pt.PerformanceTracker.organization.departmentDesignation.dto.requestDto.CreateDepartmentDesignationRequestDto;
import com.pt.PerformanceTracker.organization.departmentDesignation.service.DepartmentDesignationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/department-designations")
@RequiredArgsConstructor
public class DepartmentDesignationController
{
    private final DepartmentDesignationService departmentDesignationService;

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PostMapping("/create")
    public ResponseEntity<ApiResponse<DepartmentDesignationResponseDto>> createDepartmentDesignation(@Valid @RequestBody CreateDepartmentDesignationRequestDto requestDto)
    {
       return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponseBuilder.created(ApiMessages.DEPARTMENT_DESIGNATION_CREATED,departmentDesignationService.createDepartmentDesignation(requestDto)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DepartmentDesignationResponseDto>> getDepartmentDesignationById(@PathVariable Long id)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.DEPARTMENT_DESIGNATION_FETCHED,departmentDesignationService.getDepartmentDesignationById(id)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping
    public ResponseEntity<ApiResponse<Page<DepartmentDesignationResponseDto>>> getDepartmentDesignations(@RequestParam(required = false) Long departmentId, @RequestParam(required = false) Long designationId, @RequestParam(defaultValue = "false") boolean activeOnly, @ParameterObject Pageable pageable)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.DEPARTMENT_DESIGNATION_FETCHED, departmentDesignationService.getDepartmentDesignations(departmentId, designationId, activeOnly, pageable)));
    }


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PatchMapping("/activate/{id}")
    public ResponseEntity<ApiResponse<DepartmentDesignationResponseDto>>  activateDepartmentDesignation(@PathVariable Long id)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.DEPARTMENT_DESIGNATION_ACTIVATED,departmentDesignationService.activateDepartmentDesignation(id)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PatchMapping("/deactivate/{id}")
    public ResponseEntity<ApiResponse<DepartmentDesignationResponseDto>>  deactivateDepartmentDesignation(@PathVariable Long id)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.DEPARTMENT_DESIGNATION_DEACTIVATED,departmentDesignationService.deactivateDepartmentDesignation(id)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @Operation(summary = "Change the department or designation of an unused link", description = "Returns 409 while employees use the link. MANAGER: own department only.")
    @PatchMapping("/update/{id}")
    public ResponseEntity<ApiResponse<DepartmentDesignationResponseDto>> updateDepartmentDesignation(@PathVariable Long id, @Valid @RequestBody UpdateDepartmentDesignationRequestDto request)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.DEPARTMENT_DESIGNATION_UPDATED, departmentDesignationService.updateDepartmentDesignation(id, request)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @Operation(summary = "Permanently delete a department-designation link", description = "Removes the row from the database. Returns 409 while other records still use it.")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id)
    {
        departmentDesignationService.deleteDepartmentDesignation(id);
        return ResponseEntity.noContent().build();
    }
}
