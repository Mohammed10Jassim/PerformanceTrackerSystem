package com.pt.PerformanceTracker.performance.kra.dto;

import jakarta.validation.constraints.Size;

/**
 * PATCH-style request: a null field is left unchanged.
 * projectId / departmentId move the KRA to that project-department mapping,
 * which must already exist. Only ADMIN / HR_ADMIN may change the department.
 */
public record ProjectKraUpdateRequest(

        @Size(max = 150)
        String kraName,

        @Size(max = 500)
        String description,

        Long projectId,

        Long departmentId
) {
}