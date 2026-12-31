package com.pt.PerformanceTracker.performance.kra.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.pt.PerformanceTracker.performance.kra.entity.ProjectKraEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ProjectKraRepository extends JpaRepository<ProjectKraEntity, Long>, JpaSpecificationExecutor<ProjectKraEntity>
{
    boolean existsByProjectDepartmentIdAndKraNameIgnoreCase(Long projectDepartmentId, String kraName);

    @Query("select count(k) from ProjectKpaEntity k where k.projectKra.id = :id")
    long countKpas(@Param("id") Long id);
}
