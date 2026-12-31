package com.pt.PerformanceTracker.organization.projects.dto;

/** Partial update of a project-department link: a null field is left unchanged. */
public record ProjectDepartmentUpdateRequest(

        Long projectId,

        Long departmentId
) {
}
