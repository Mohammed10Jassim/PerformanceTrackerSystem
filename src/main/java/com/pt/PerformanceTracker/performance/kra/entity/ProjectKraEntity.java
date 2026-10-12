package com.pt.PerformanceTracker.performance.kra.entity;

import com.pt.PerformanceTracker.common.entity.BaseEntity;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectDepartmentEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "project_kras",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_project_department_kra_name",
                        columnNames = {
                                "project_department_id",
                                "kra_name"
                        }
                )
        },
        indexes = {
                @Index(
                        name = "idx_project_kra_project_department",
                        columnList = "project_department_id"
                ),
                @Index(
                        name = "idx_project_kra_name",
                        columnList = "kra_name"
                ),
                @Index(
                        name = "idx_project_kra_active",
                        columnList = "is_active"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectKraEntity extends BaseEntity
{

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_department_id", nullable = false, foreignKey = @ForeignKey(name = "fk_project_kra_project_department"))
    private ProjectDepartmentEntity projectDepartment;

    @Column(name = "kra_name", nullable = false, length = 150)
    private String kraName;

    @Column(name = "description", length = 500)
    private String description;
}