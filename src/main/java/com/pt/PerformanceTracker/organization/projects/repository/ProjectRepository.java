package com.pt.PerformanceTracker.organization.projects.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface ProjectRepository extends JpaRepository<ProjectEntity, Long>, JpaSpecificationExecutor<ProjectEntity>
{
    boolean existsByProjectNameIgnoreCase(String projectName);

    @Query("select count(d) from ProjectDepartmentEntity d where d.project.id = :id")
    long countDepartmentLinks(@Param("id") Long id);
}
