package com.pt.PerformanceTracker.performance.kpa.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    @Query("select count(a) from ProjectKpaEmployeeEntity a where a.projectKpa.id = :id and a.active = true")
    long countActiveAssignments(@Param("id") Long id);

    /* Active and inactive tasks, of assigned and unassigned employees. */
    @Query("select count(t) from ProjectKpaTaskEntity t where t.kpaEmployeeAssignment.projectKpa.id = :id")
    long countTasks(@Param("id") Long id);

    @Modifying(flushAutomatically = true)
    @Query("delete from ProjectKpaEmployeeEntity a where a.projectKpa.id = :id and a.active = false")
    void deleteInactiveAssignments(@Param("id") Long id);
}
