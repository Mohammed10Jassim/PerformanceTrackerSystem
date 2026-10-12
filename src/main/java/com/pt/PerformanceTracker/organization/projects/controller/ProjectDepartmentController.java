package com.pt.PerformanceTracker.organization.projects.controller;

import com.pt.PerformanceTracker.organization.projects.dto.ProjectDepartmentCreateRequest;
import com.pt.PerformanceTracker.organization.projects.dto.ProjectDepartmentResponse;
import com.pt.PerformanceTracker.organization.projects.enums.ProjectStatus;
import com.pt.PerformanceTracker.organization.projects.service.ProjectDepartmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/project-departments")
@RequiredArgsConstructor
public class ProjectDepartmentController {

    private final ProjectDepartmentService projectDepartmentService;


    @PreAuthorize("hasAnyRole('ADMIN','HR_ADMIN')")
    @PostMapping("/assign")
    public ResponseEntity<ProjectDepartmentResponse> assignDepartmentToProject(@Valid @RequestBody ProjectDepartmentCreateRequest request)
    {
        return ResponseEntity.status(HttpStatus.CREATED).body(projectDepartmentService.assignDepartmentToProject(request));
    }


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping("/{id}")
    public ResponseEntity<ProjectDepartmentResponse> getById(@PathVariable Long id)
    {
        return ResponseEntity.ok(projectDepartmentService.getById(id));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping
    public ResponseEntity<Page<ProjectDepartmentResponse>> getProjectDepartments(@RequestParam(required = false) Long projectId, @RequestParam(required = false) Long departmentId, @RequestParam(required = false)ProjectStatus projectStatus, @RequestParam(defaultValue = "false") boolean activeOnly, Pageable pageable)
    {
        return ResponseEntity.ok(projectDepartmentService.getProjectDepartments(projectId, departmentId,projectStatus, activeOnly, pageable));
    }


    @PreAuthorize("hasAnyRole('ADMIN','HR_ADMIN')")
    @PatchMapping("/activate/{id}")
    public ResponseEntity<Void> activate(@PathVariable Long id)
    {
        projectDepartmentService.activate(id);
        return ResponseEntity.noContent().build();
    }


    @PreAuthorize("hasAnyRole('ADMIN','HR_ADMIN')")
    @PatchMapping("/deactivate/{id}")
    public ResponseEntity<Void> deactivate(@PathVariable Long id)
    {
        projectDepartmentService.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}