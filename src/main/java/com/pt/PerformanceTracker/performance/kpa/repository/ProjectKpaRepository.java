package com.pt.PerformanceTracker.performance.kpa.repository;

import com.pt.PerformanceTracker.performance.kpa.entity.ProjectKpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface ProjectKpaRepository extends JpaRepository<ProjectKpaEntity, Long> , JpaSpecificationExecutor<ProjectKpaEntity>
{
    boolean existsByProjectKraIdAndKpaNameIgnoreCase(Long projectKraId, String kpaName);
}