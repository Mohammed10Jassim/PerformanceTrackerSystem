package com.pt.PerformanceTracker.performance.kra.controller;

import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import com.pt.PerformanceTracker.performance.kra.dto.ProjectKraCreateRequest;
import com.pt.PerformanceTracker.performance.kra.dto.ProjectKraResponse;
import com.pt.PerformanceTracker.performance.kra.dto.ProjectKraUpdateRequest;
import com.pt.PerformanceTracker.performance.kra.service.ProjectKraService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/project-kras")
@RequiredArgsConstructor
public class ProjectKraController {

    private final ProjectKraService projectKraService;


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PostMapping("/create")
    public ResponseEntity<ProjectKraResponse> createKra(@Valid @RequestBody ProjectKraCreateRequest request)
    {
        return ResponseEntity.status(HttpStatus.CREATED).body(projectKraService.createKra(request));
    }


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping("/{kraId}")
    public ResponseEntity<ProjectKraResponse> getKraById(@PathVariable Long kraId)
    {
        return ResponseEntity.ok(projectKraService.getKraById(kraId));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping
    public ResponseEntity<Page<ProjectKraResponse>> getProjectKras(@RequestParam(required = false) Long projectDepartmentId, @RequestParam(required = false) Long projectId, @RequestParam(required = false) Long departmentId, @RequestParam(required = false) Long employeeId, @RequestParam(required = false) String search, @RequestParam(defaultValue = "false") boolean activeOnly, @ParameterObject Pageable pageable)
    {
        return ResponseEntity.ok(projectKraService.getProjectKras(projectDepartmentId, projectId, departmentId, employeeId, search, activeOnly, pageable));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PatchMapping("/update/{kraId}")
    public ResponseEntity<ProjectKraResponse> updateKra(@PathVariable Long kraId, @Valid @RequestBody ProjectKraUpdateRequest request)
    {
        return ResponseEntity.ok(projectKraService.updateKra(kraId, request));
    }


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PatchMapping("/activate/{kraId}")
    public ResponseEntity<Void> activateKra(@PathVariable Long kraId)
    {
        projectKraService.activateKra(kraId);
        return ResponseEntity.noContent().build();
    }


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PatchMapping("/deactivate/{kraId}")
    public ResponseEntity<Void> deactivateKra(@PathVariable Long kraId)
    {
        projectKraService.deactivateKra(kraId);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @Operation(summary = "Permanently delete a KRA", description = "Removes the row from the database. Returns 409 while other records still use it.")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id)
    {
        projectKraService.deleteKra(id);
        return ResponseEntity.noContent().build();
    }
}
