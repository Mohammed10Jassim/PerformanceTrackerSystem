package com.pt.PerformanceTracker.organization.projects.controller;

import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import com.pt.PerformanceTracker.organization.projects.dto.ProjectDepartmentUpdateRequest;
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
    public ResponseEntity<Page<ProjectDepartmentResponse>> getProjectDepartments(@RequestParam(required = false) Long projectId, @RequestParam(required = false) Long departmentId, @RequestParam(required = false)ProjectStatus projectStatus, @RequestParam(defaultValue = "false") boolean activeOnly, @ParameterObject Pageable pageable)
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

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @Operation(summary = "Change the project or department of an unused link", description = "Returns 409 while KRAs use the link.")
    @PatchMapping("/update/{id}")
    public ResponseEntity<ProjectDepartmentResponse> update(@PathVariable Long id, @Valid @RequestBody ProjectDepartmentUpdateRequest request)
    {
        return ResponseEntity.ok(projectDepartmentService.update(id, request));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @Operation(summary = "Permanently delete a project-department link", description = "Removes the row from the database. Returns 409 while other records still use it.")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id)
    {
        projectDepartmentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
