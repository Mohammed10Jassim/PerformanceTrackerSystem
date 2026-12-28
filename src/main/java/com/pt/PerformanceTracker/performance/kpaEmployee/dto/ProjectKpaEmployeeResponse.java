package com.pt.PerformanceTracker.performance.kpaEmployee.dto;

import java.math.BigDecimal;

public record ProjectKpaEmployeeResponse(

        Long id,

        Long projectKpaId,

        Long employeeId,

        BigDecimal completionPercentage,

        Boolean active,

        Long employeeCode,

        String employeeName,

        String projectKpaName,

        Long projectKraId,

        String projectKraName,

        Long projectId,

        String projectName,

        Long departmentId,

        String departmentName
) {
}