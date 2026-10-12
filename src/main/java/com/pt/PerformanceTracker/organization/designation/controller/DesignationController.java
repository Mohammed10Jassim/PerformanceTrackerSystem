package com.pt.PerformanceTracker.organization.designation.controller;

import com.pt.PerformanceTracker.common.response.ApiResponse;
import com.pt.PerformanceTracker.common.response.ApiResponseBuilder;
import com.pt.PerformanceTracker.common.constants.ApiMessages;
import com.pt.PerformanceTracker.organization.designation.dto.requestDto.CreateDesignationRequestDto;
import com.pt.PerformanceTracker.organization.designation.dto.requestDto.UpdateDesignationRequestDto;
import com.pt.PerformanceTracker.organization.designation.dto.responseDto.DesignationResponseDto;
import com.pt.PerformanceTracker.organization.designation.service.DesignationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/designations")
@RequiredArgsConstructor
public class DesignationController {

    private final DesignationService designationService;

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PostMapping("/create")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<?> createDesignation(@Valid @RequestBody CreateDesignationRequestDto request)
    {
        return ApiResponseBuilder.created(ApiMessages.DESIGNATION_CREATED, designationService.createDesignation(request));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping("/{designationId}")
    public ApiResponse<?> getDesignationById(@PathVariable Long designationId)
    {
        return ApiResponseBuilder.success(ApiMessages.DESIGNATION_FETCHED, designationService.getDesignationById(designationId));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping
    public ApiResponse<?> getAllDesignations(@RequestParam(defaultValue = "false") boolean activeOnly, Pageable pageable) {

        return ApiResponseBuilder.success(ApiMessages.DESIGNATION_LIST_FETCHED, designationService.getAllDesignations(activeOnly,pageable));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PutMapping("/update/{designationId}")
    public ApiResponse<?> updateDesignation(@PathVariable Long designationId, @Valid @RequestBody UpdateDesignationRequestDto request)
    {
        return ApiResponseBuilder.success(ApiMessages.DESIGNATION_UPDATED, designationService.updateDesignation(designationId, request));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PatchMapping("/activate/{designationId}")
    public ApiResponse<DesignationResponseDto> activateDesignation(@PathVariable Long designationId)
    {
        return ApiResponseBuilder.success(ApiMessages.DESIGNATION_ACTIVATED, designationService.activateDesignation(designationId));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @PatchMapping("/deactivate/{designationId}")
    public ApiResponse<DesignationResponseDto> deactivateDesignation(@PathVariable Long designationId)
    {
        return ApiResponseBuilder.success(ApiMessages.DESIGNATION_DEACTIVATED, designationService.deactivateDesignation(designationId));
    }
}