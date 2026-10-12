package com.pt.PerformanceTracker.performance.kpaTask.entity;

import com.pt.PerformanceTracker.common.entity.BaseEntity;
import com.pt.PerformanceTracker.performance.kpaEmployee.entity.ProjectKpaEmployeeEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "project_kpa_tasks",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_kpa_employee_task_name",
                        columnNames = {
                                "project_kpa_employee_id",
                                "task_name"
                        }
                )
        },
        indexes = {
                @Index(
                        name = "idx_kpa_task_assignment",
                        columnList = "project_kpa_employee_id"
                ),
                @Index(
                        name = "idx_kpa_task_status",
                        columnList = "status"
                ),
                @Index(
                        name = "idx_kpa_task_active",
                        columnList = "is_active"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectKpaTaskEntity extends BaseEntity
{

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_kpa_employee_id", nullable = false, foreignKey = @ForeignKey(name = "fk_kpa_task_assignment"))
    private ProjectKpaEmployeeEntity kpaEmployeeAssignment;


    @Column(name = "task_name", nullable = false, length = 200)
    private String taskName;


    @Column(name = "description", length = 1000)
    private String description;


    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private TaskStatus status = TaskStatus.PENDING;
}