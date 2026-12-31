package com.pt.PerformanceTracker.performance.kpaEmployee.dto;

/** Partial update of a KPA assignment: a null field is left unchanged. */
public record ProjectKpaEmployeeUpdateRequest(

        Long projectKpaId,

        Long employeeId
) {
}
