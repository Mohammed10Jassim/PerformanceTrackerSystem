package com.pt.PerformanceTracker.performance.kra.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import com.pt.PerformanceTracker.performance.kra.entity.ProjectKraEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ProjectKraRepository extends JpaRepository<ProjectKraEntity, Long>, JpaSpecificationExecutor<ProjectKraEntity>
{
    boolean existsByProjectDepartmentIdAndKraNameIgnoreCase(Long projectDepartmentId, String kraName);

    /* Loads everything the access check and the response need in one query. */
    @Override
    @EntityGraph(attributePaths = {"projectDepartment.project", "projectDepartment.department"})
    Optional<ProjectKraEntity> findById(Long id);
}
