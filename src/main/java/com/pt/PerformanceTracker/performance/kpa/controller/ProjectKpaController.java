package com.pt.PerformanceTracker.performance.kpa.controller;

import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import com.pt.PerformanceTracker.performance.kpa.dto.ProjectKpaCreateRequest;
import com.pt.PerformanceTracker.performance.kpa.dto.ProjectKpaResponse;
import com.pt.PerformanceTracker.performance.kpa.dto.ProjectKpaUpdateRequest;
import com.pt.PerformanceTracker.performance.kpa.service.ProjectKpaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/project-kpas")
@RequiredArgsConstructor
public class ProjectKpaController
{
    private final ProjectKpaService projectKpaService;


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PostMapping("/create")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectKpaResponse createProjectKpa(@Valid @RequestBody ProjectKpaCreateRequest request)
    {
        return projectKpaService.createProjectKpa(request);
    }


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping("/{projectKpaId}")
    public ProjectKpaResponse getProjectKpaById(@PathVariable Long projectKpaId)
    {
        return projectKpaService.getProjectKpaById(projectKpaId);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping
    public ResponseEntity<Page<ProjectKpaResponse>> getProjectKpas(@RequestParam(required = false) Long projectKraId, @RequestParam(required = false) Long projectId, @RequestParam(required = false) Long departmentId, @RequestParam(required = false) Long employeeId, @RequestParam(required = false) String search, @RequestParam(defaultValue = "false") boolean activeOnly, @ParameterObject Pageable pageable)
    {
        return ResponseEntity.ok(projectKpaService.getProjectKpas(projectKraId, projectId, departmentId, employeeId, search, activeOnly, pageable));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PatchMapping("/update/{projectKpaId}")
    public ProjectKpaResponse updateProjectKpa(@PathVariable Long projectKpaId, @Valid @RequestBody ProjectKpaUpdateRequest request)
    {
        return projectKpaService.updateProjectKpa(projectKpaId, request);
    }


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PatchMapping("/activate/{projectKpaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activateProjectKpa(@PathVariable Long projectKpaId)
    {
        projectKpaService.activateProjectKpa(projectKpaId);
    }


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PatchMapping("/deactivate/{projectKpaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateProjectKpa(@PathVariable Long projectKpaId)
    {
        projectKpaService.deactivateProjectKpa(projectKpaId);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @Operation(summary = "Permanently delete a KPA", description = "Removes the row and its unassigned (inactive) assignments from the database. Returns 409 while employees are assigned or it has tasks.")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id)
    {
        projectKpaService.deleteProjectKpa(id);
        return ResponseEntity.noContent().build();
    }
}
