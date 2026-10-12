package com.pt.PerformanceTracker.organization.projects.entity;


import com.pt.PerformanceTracker.common.entity.BaseEntity;
import com.pt.PerformanceTracker.organization.department.entity.DepartmentEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "project_departments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_project_department", columnNames = {"project_id", "department_id"})
        },
        indexes = {
                @Index(name = "idx_project_department_project", columnList = "project_id"),
                @Index(name = "idx_project_department_department", columnList = "department_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectDepartmentEntity extends BaseEntity
{

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false, foreignKey = @ForeignKey(name = "fk_project_department_project"))
    private ProjectEntity project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false, foreignKey = @ForeignKey(name = "fk_project_department_department"))
    private DepartmentEntity department;
}