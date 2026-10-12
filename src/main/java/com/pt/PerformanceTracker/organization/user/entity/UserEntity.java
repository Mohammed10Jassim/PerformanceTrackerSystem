package com.pt.PerformanceTracker.organization.user.entity;

import com.pt.PerformanceTracker.common.entity.BaseEntity;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.security.role.entity.RoleEntity;
import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users", uniqueConstraints = {@UniqueConstraint(name = "uk_user_keycloak_id", columnNames = "keycloak_id"), @UniqueConstraint(name = "uk_user_email", columnNames = "email"), @UniqueConstraint(name = "uk_user_employee", columnNames = "employee_id")}, indexes = {@Index(name = "idx_user_keycloak_id", columnList = "keycloak_id"), @Index(name = "idx_user_email", columnList = "email"), @Index(name = "idx_user_employee", columnList = "employee_id"),@Index(name = "idx_user_enabled", columnList = "enabled")})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserEntity extends BaseEntity
{

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, foreignKey = @ForeignKey(name = "fk_user_employee"))
    private EmployeeEntity employee;


    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;


    @Column(name = "last_name", length = 100)
    private String lastName;


    @Column(name = "keycloak_id", nullable = false, length = 100)
    private String keycloakId;


    @Column(name = "email", nullable = false, length = 150)
    private String email;


    @Builder.Default
    @Column(name = "enabled", nullable = false)
    private Boolean enabled = true;


    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id", foreignKey = @ForeignKey(name = "fk_user_role_user")), inverseJoinColumns = @JoinColumn(name = "role_id", foreignKey = @ForeignKey(name = "fk_user_role_role")), uniqueConstraints = {@UniqueConstraint(name = "uk_user_role", columnNames = {"user_id", "role_id"})})
    @Builder.Default
    private Set<RoleEntity> roles = new HashSet<>();
}