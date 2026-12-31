package com.pt.PerformanceTracker.organization.departmentDesignation.dto.requestDto;

/** Partial update of a department-designation link: a null field is left unchanged. */
public record UpdateDepartmentDesignationRequestDto(

        Long departmentId,

        Long designationId
) {
}
