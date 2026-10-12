package com.pt.PerformanceTracker.organization.department.entity;

import com.pt.PerformanceTracker.common.entity.BaseEntity;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectDepartmentEntity;
import jakarta.persistence.*;
import lombok.*;

import java.util.Set;

@Entity
@Table(name="departments",
        uniqueConstraints =
                {
                        @UniqueConstraint(
                                 name="uk_department_code",
                                 columnNames = "department_code"
                        ),
                        @UniqueConstraint(
                                name = "uk_department_name",
                                columnNames = "department_name"
                        )
                },
        indexes = {
                @Index(
                        name = "idx_department_code",
                        columnList = "department_code"
                ),
                @Index(
                        name = "idx_department_name",
                        columnList = "department_name"
                )
        }

)

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder

public class DepartmentEntity extends BaseEntity
{
    @Column(name ="department_code",nullable = false,updatable = false)
    private Long departmentCode;

    @Column(name="department_name",nullable = false,length=150)
    private String departmentName;

    @Column(length=500)
    private String description;

    @OneToMany(mappedBy = "department", fetch = FetchType.LAZY)
    private Set<ProjectDepartmentEntity> projectDepartments;
}
