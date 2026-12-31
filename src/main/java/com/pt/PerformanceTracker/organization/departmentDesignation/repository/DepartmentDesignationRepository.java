package com.pt.PerformanceTracker.organization.departmentDesignation.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.pt.PerformanceTracker.organization.departmentDesignation.entity.DepartmentDesignationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DepartmentDesignationRepository extends JpaRepository<DepartmentDesignationEntity, Long>, JpaSpecificationExecutor<DepartmentDesignationEntity> {

    boolean existsByDepartmentIdAndDesignationId(Long departmentId, Long designationId);
    Optional<DepartmentDesignationEntity> findByDepartmentIdAndDesignationId(Long departmentId, Long designationId);
    List<DepartmentDesignationEntity> findAllByDesignationId(Long designationId);

    List<DepartmentDesignationEntity> findAllByDesignationIdIn(Collection<Long> designationIds);

    @Query("select count(distinct e.id) from EmployeeEntity e join e.departmentDesignations d where d.id = :id")
    long countEmployees(@Param("id") Long id);
}
