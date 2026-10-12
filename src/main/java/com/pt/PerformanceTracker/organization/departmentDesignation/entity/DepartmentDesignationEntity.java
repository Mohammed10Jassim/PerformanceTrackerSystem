package com.pt.PerformanceTracker.organization.departmentDesignation.entity;


import com.pt.PerformanceTracker.common.entity.BaseEntity;
import com.pt.PerformanceTracker.organization.department.entity.DepartmentEntity;
import com.pt.PerformanceTracker.organization.designation.entity.DesignationEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "department_designations",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_department_designation",
                        columnNames = {
                                "department_id",
                                "designation_id"
                        }
                )
        },
        indexes = {
                @Index(
                        name = "idx_department_designation_department",
                        columnList = "department_id"
                ),
                @Index(
                        name = "idx_department_designation_designation",
                        columnList = "designation_id"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DepartmentDesignationEntity extends BaseEntity
{

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false, foreignKey = @ForeignKey(name = "fk_departmentdesignation_department"))
    private DepartmentEntity department;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "designation_id", nullable = false, foreignKey = @ForeignKey(name = "fk_departmentdesignation_designation"))
    private DesignationEntity designation;

}