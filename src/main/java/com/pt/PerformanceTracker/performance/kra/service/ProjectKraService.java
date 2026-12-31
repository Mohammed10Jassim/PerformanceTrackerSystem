package com.pt.PerformanceTracker.performance.kra.service;

import com.pt.PerformanceTracker.performance.kra.dto.ProjectKraCreateRequest;
import com.pt.PerformanceTracker.performance.kra.dto.ProjectKraResponse;
import com.pt.PerformanceTracker.performance.kra.dto.ProjectKraUpdateRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProjectKraService {

    ProjectKraResponse createKra(ProjectKraCreateRequest request);

    ProjectKraResponse getKraById(Long kraId);

    Page<ProjectKraResponse> getProjectKras(Long projectDepartmentId, Long projectId, Long departmentId, Long employeeId, String search, boolean activeOnly, Pageable pageable);

    ProjectKraResponse updateKra(Long kraId, ProjectKraUpdateRequest request);

    void activateKra(Long kraId);

    void deactivateKra(Long kraId);

    void deleteKra(Long kraId);
}
