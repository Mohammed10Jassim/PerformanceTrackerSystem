package com.pt.PerformanceTracker.performance.kpa.repository;

import com.pt.PerformanceTracker.performance.kpa.entity.ProjectKpaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface ProjectKpaRepository extends JpaRepository<ProjectKpaEntity, Long> , JpaSpecificationExecutor<ProjectKpaEntity>
{
    boolean existsByProjectKraIdAndKpaNameIgnoreCase(Long projectKraId, String kpaName);

    /* Loads the names shown in the list response in the same query. */
    @Override
    @EntityGraph(attributePaths = {"projectKra.projectDepartment.project", "projectKra.projectDepartment.department"})
    Page<ProjectKpaEntity> findAll(Specification<ProjectKpaEntity> specification, Pageable pageable);

    /* Loads everything the access check and the response need in one query. */
    @Override
    @EntityGraph(attributePaths = {"projectKra.projectDepartment.project", "projectKra.projectDepartment.department"})
    Optional<ProjectKpaEntity> findById(Long id);
}
