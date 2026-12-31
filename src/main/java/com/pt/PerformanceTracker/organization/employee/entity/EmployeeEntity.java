package com.pt.PerformanceTracker.organization.employee.entity;

import com.pt.PerformanceTracker.common.entity.BaseEntity;
import com.pt.PerformanceTracker.organization.departmentDesignation.entity.DepartmentDesignationEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(
        name = "employees",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_employee_code",
                        columnNames = "employee_code"
                ),
                @UniqueConstraint(
                        name = "uk_employee_email",
                        columnNames = "email"
                )
        },
        indexes = {
                @Index(
                        name = "idx_employee_email",
                        columnList = "email"
                ),
                @Index(
                        name = "idx_employee_code",
                        columnList = "employee_code"
                ),
                @Index(
                        name = "idx_employee_active",
                        columnList = "is_active"
                ),
                @Index(
                        name = "idx_employee_first_name",
                        columnList = "first_name"
                ),
                @Index(
                        name = "idx_employee_last_name",
                        columnList = "last_name"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeEntity extends BaseEntity {

    @Column(name = "employee_code", nullable = false)
    private Long employeeCode;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "email", nullable = false, length = 150)
    private String email;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "joining_date")
    private LocalDate joiningDate;

    /*
     * When the photo last changed; null without a photo. Lists read it instead of the photo table.
     * Not updatable: only EmployeeRepository.setPhotoUpdatedAt writes it, so saving an employee
     * at the same moment cannot put an old value back.
     */
    @Column(name = "photo_updated_at", insertable = false, updatable = false)
    private LocalDateTime photoUpdatedAt;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "employee_department_designations",

            joinColumns = @JoinColumn(
                    name = "employee_id",
                    nullable = false,
                    foreignKey = @ForeignKey(
                            name = "fk_employee_department_designation_employee"
                    )
            ),

            inverseJoinColumns = @JoinColumn(
                    name = "department_designation_id",
                    nullable = false,
                    foreignKey = @ForeignKey(
                            name = "fk_employee_department_designation_mapping"
                    )
            ),

            uniqueConstraints = {
                    @UniqueConstraint(
                            name = "uk_employee_department_designation",
                            columnNames = {
                                    "employee_id",
                                    "department_designation_id"
                            }
                    )
            },

            indexes = {
                    @Index(
                            name = "idx_employee_department_designation_employee",
                            columnList = "employee_id"
                    ),
                    @Index(
                            name = "idx_employee_department_designation_mapping",
                            columnList = "department_designation_id"
                    )
            }
    )
    @Builder.Default
    private Set<DepartmentDesignationEntity> departmentDesignations = new HashSet<>();
}