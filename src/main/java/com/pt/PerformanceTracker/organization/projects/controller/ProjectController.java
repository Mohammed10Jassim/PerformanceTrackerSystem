package com.pt.PerformanceTracker.organization.projects.controller;

import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import com.pt.PerformanceTracker.organization.projects.dto.ProjectCreateRequest;
import com.pt.PerformanceTracker.organization.projects.dto.ProjectResponse;
import com.pt.PerformanceTracker.organization.projects.dto.ProjectUpdateRequest;
import com.pt.PerformanceTracker.organization.projects.enums.ProjectStatus;
import com.pt.PerformanceTracker.organization.projects.service.ProjectService;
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
@RequestMapping("/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;


    @PreAuthorize("hasAnyRole('ADMIN','HR_ADMIN')")
    @PostMapping("/create")
    public ResponseEntity<ProjectResponse> createProject(@Valid @RequestBody ProjectCreateRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED).body(projectService.createProject(request));
    }


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping("/{projectId}")
    public ResponseEntity<ProjectResponse> getProjectById(@PathVariable Long projectId){

        return ResponseEntity.ok(projectService.getProjectById(projectId));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping
    public ResponseEntity<Page<ProjectResponse>> getProjects(@RequestParam(required = false) ProjectStatus status, @RequestParam(required = false) String search, @RequestParam(defaultValue = "false") boolean activeOnly, @ParameterObject Pageable pageable)
    {

        return ResponseEntity.ok(projectService.getProjects(status, search, activeOnly, pageable));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping("/{projectId}/available-statuses")
    public ResponseEntity<List<ProjectStatus>> getAvailableStatuses(@PathVariable Long projectId)
    {
        return ResponseEntity.ok(projectService.getAvailableStatuses(projectId));
    }


    @PreAuthorize("hasAnyRole('ADMIN','HR_ADMIN')")
    @PatchMapping("/update/{projectId}")
    public ResponseEntity<ProjectResponse> updateProject(@PathVariable Long projectId, @Valid @RequestBody ProjectUpdateRequest request)
    {
        return ResponseEntity.ok(projectService.updateProject(projectId, request));
    }

    @PreAuthorize("hasAnyRole('ADMIN','HR_ADMIN')")
    @PatchMapping("/activate/{projectId}")
    public ResponseEntity<Void> activateProject(@PathVariable Long projectId) {

        projectService.activateProject(projectId);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasAnyRole('ADMIN','HR_ADMIN')")
    @PatchMapping("/update/status/{projectId}")
    public ResponseEntity<ProjectResponse> updateProjectStatus(@PathVariable Long projectId, @RequestParam ProjectStatus status)
    {
        return ResponseEntity.ok(projectService.updateProjectStatus(projectId, status));
    }



    @PreAuthorize("hasAnyRole('ADMIN','HR_ADMIN')")
    @PatchMapping("/deactivate/{projectId}")
    public ResponseEntity<Void> deactivateProject(@PathVariable Long projectId)
    {
        projectService.deactivateProject(projectId);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @Operation(summary = "Permanently delete a project", description = "Removes the row from the database. Returns 409 while other records still use it.")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id)
    {
        projectService.deleteProject(id);
        return ResponseEntity.noContent().build();
    }
}
