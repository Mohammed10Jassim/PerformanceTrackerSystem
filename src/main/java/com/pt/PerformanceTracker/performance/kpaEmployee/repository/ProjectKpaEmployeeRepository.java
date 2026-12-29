package com.pt.PerformanceTracker.performance.kpaEmployee.repository;

import com.pt.PerformanceTracker.performance.kpaEmployee.entity.ProjectKpaEmployeeEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProjectKpaEmployeeRepository extends JpaRepository<ProjectKpaEmployeeEntity, Long>, JpaSpecificationExecutor<ProjectKpaEmployeeEntity> {

    Optional<ProjectKpaEmployeeEntity> findByIdAndEmployeeIdAndActiveTrue(Long assignmentId, Long employeeId);

    Optional<ProjectKpaEmployeeEntity> findByProjectKpaIdAndEmployeeId(Long projectKpaId, Long employeeId);

    /*
     * Used when checking whether an employee has
     * an active assignment to a particular KPA.
     */
    Optional<ProjectKpaEmployeeEntity> findByProjectKpaIdAndEmployeeIdAndActiveTrue(Long projectKpaId, Long employeeId);

    boolean existsByProjectKpaIdAndEmployeeId(Long projectKpaId, Long employeeId);

    @Query("""
        SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END
        FROM ProjectKpaEmployeeEntity a
        WHERE a.projectKpa.projectKra.id = :kraId
          AND a.employee.id = :employeeId
          AND a.active = true
        """)
    boolean existsActiveAssignmentForKra(@Param("kraId") Long kraId, @Param("employeeId") Long employeeId);

    /* Loads the names shown in the list response in the same query. */
    @Override
    @EntityGraph(attributePaths = {"employee", "projectKpa.projectKra.projectDepartment.project", "projectKpa.projectKra.projectDepartment.department"})
    Page<ProjectKpaEmployeeEntity> findAll(Specification<ProjectKpaEmployeeEntity> specification, Pageable pageable);

    /* Loads everything the access check and the response need in one query. */
    @Override
    @EntityGraph(attributePaths = {"employee", "projectKpa.projectKra.projectDepartment.project", "projectKpa.projectKra.projectDepartment.department"})
    Optional<ProjectKpaEmployeeEntity> findById(Long id);
}
