package com.pt.PerformanceTracker.organization.employee.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<EmployeeEntity, Long>, JpaSpecificationExecutor<EmployeeEntity> {

    Optional<EmployeeEntity> findByEmployeeCode(Long employeeCode);

    boolean existsByEmployeeCode(Long employeeCode);

    Optional<EmployeeEntity> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    /* Loads everything the access check and the response need in one query. */
    @Override
    @EntityGraph(attributePaths = {"departmentDesignations.department", "departmentDesignations.designation"})
    Optional<EmployeeEntity> findById(Long id);
}
