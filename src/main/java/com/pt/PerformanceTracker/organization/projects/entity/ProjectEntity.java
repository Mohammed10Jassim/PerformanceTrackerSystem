package com.pt.PerformanceTracker.organization.projects.entity;


import com.pt.PerformanceTracker.common.entity.BaseEntity;
import com.pt.PerformanceTracker.organization.projects.enums.ProjectStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.Set;

@Entity
@Table(name = "projects", indexes = {@Index(name = "idx_project_name",columnList = "project_name"), @Index(name = "idx_project_start_date", columnList = "start_date"), @Index(name = "idx_project_end_date", columnList = "end_date"),@Index(name = "idx_project_status",columnList = "status")})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectEntity extends BaseEntity
{

    @Column(name = "project_name", nullable = false, length = 150)
    private String projectName;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @OneToMany(mappedBy = "project", fetch = FetchType.LAZY)
    private Set<ProjectDepartmentEntity> projectDepartments;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "status",
            nullable = false,
            length = 30
    )
    @Builder.Default
    private ProjectStatus status = ProjectStatus.DRAFT;
}
