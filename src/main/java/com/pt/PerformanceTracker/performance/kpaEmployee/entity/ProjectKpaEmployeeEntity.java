package com.pt.PerformanceTracker.performance.kpaEmployee.entity;

import com.pt.PerformanceTracker.common.entity.BaseEntity;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.performance.kpa.entity.ProjectKpaEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(
        name = "project_kpa_employees",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_project_kpa_employee",
                        columnNames = {
                                "project_kpa_id",
                                "employee_id"
                        }
                )
        },
        indexes = {
                @Index(
                        name = "idx_project_kpa_employee_kpa",
                        columnList = "project_kpa_id"
                ),
                @Index(
                        name = "idx_project_kpa_employee_employee",
                        columnList = "employee_id"
                ),
                @Index(
                        name = "idx_project_kpa_employee_active",
                        columnList = "is_active"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectKpaEmployeeEntity extends BaseEntity
{
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_kpa_id", nullable = false, foreignKey = @ForeignKey(name = "fk_project_kpa_employee_kpa"))
    private ProjectKpaEntity projectKpa;


    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, foreignKey = @ForeignKey(name = "fk_project_kpa_employee_employee"))
    private EmployeeEntity employee;

    @Column(name = "completion_percentage", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal completionPercentage = BigDecimal.ZERO;
}