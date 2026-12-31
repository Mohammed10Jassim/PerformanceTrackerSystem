package com.pt.PerformanceTracker.organization.projects.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectDepartmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface ProjectDepartmentRepository extends JpaRepository<ProjectDepartmentEntity, Long>, JpaSpecificationExecutor<ProjectDepartmentEntity> {

    Optional<ProjectDepartmentEntity> findByProjectIdAndDepartmentId(Long projectId, Long departmentId);
    boolean existsByProjectIdAndDepartmentId(Long projectId, Long departmentId);

    @Query("select count(k) from ProjectKraEntity k where k.projectDepartment.id = :id")
    long countKras(@Param("id") Long id);
}
