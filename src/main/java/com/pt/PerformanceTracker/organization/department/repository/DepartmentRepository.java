package com.pt.PerformanceTracker.organization.department.repository;

import org.springframework.data.repository.query.Param;
import com.pt.PerformanceTracker.organization.department.entity.DepartmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface DepartmentRepository extends JpaRepository<DepartmentEntity, Long> {

    Optional<DepartmentEntity> findByDepartmentCode(Long departmentCode);

    Optional<DepartmentEntity> findByDepartmentNameIgnoreCase(String departmentName);

    Optional<DepartmentEntity> findById(Long id);

    boolean existsByDepartmentNameIgnoreCase(String departmentName);

    List<DepartmentEntity> findByActiveTrue();

    @Query(value = "SELECT nextval('department_code_seq')", nativeQuery = true)
    Long getNextDepartmentCode();

    @Query("select count(d) from DepartmentDesignationEntity d where d.department.id = :id")
    long countDesignationLinks(@Param("id") Long id);

    @Query("select count(p) from ProjectDepartmentEntity p where p.department.id = :id")
    long countProjectLinks(@Param("id") Long id);

    @Query("select count(distinct e.id) from EmployeeEntity e join e.departmentDesignations d where d.department.id = :id")
    long countEmployees(@Param("id") Long id);
}
