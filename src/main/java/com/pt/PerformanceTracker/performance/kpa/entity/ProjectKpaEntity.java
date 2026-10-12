package com.pt.PerformanceTracker.performance.kpa.entity;

import com.pt.PerformanceTracker.common.entity.BaseEntity;
import com.pt.PerformanceTracker.performance.kra.entity.ProjectKraEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "project_kpas",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_project_kra_kpa_name",
                        columnNames = {
                                "project_kra_id",
                                "kpa_name"
                        }
                )
        },
        indexes = {
                @Index(
                        name = "idx_project_kpa_project_kra",
                        columnList = "project_kra_id"
                ),
                @Index(
                        name = "idx_project_kpa_name",
                        columnList = "kpa_name"
                ),
                @Index(
                        name = "idx_project_kpa_active",
                        columnList = "is_active"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectKpaEntity extends BaseEntity
{

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_kra_id", nullable = false, foreignKey = @ForeignKey(name = "fk_project_kpa_project_kra"))
    private ProjectKraEntity projectKra;


    @Column(name = "kpa_name", nullable = false, length = 150)
    private String kpaName;


    @Column(name = "description", length = 500)
    private String description;
}