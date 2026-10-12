package com.pt.PerformanceTracker.performance.kpaEmployee.controller;

import com.pt.PerformanceTracker.performance.kpaEmployee.dto.ProjectKpaEmployeeCreateRequest;
import com.pt.PerformanceTracker.performance.kpaEmployee.dto.ProjectKpaEmployeeResponse;
import com.pt.PerformanceTracker.performance.kpaEmployee.service.ProjectKpaEmployeeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/project-kpa-employees")
@RequiredArgsConstructor
public class ProjectKpaEmployeeController
{
    private final ProjectKpaEmployeeService projectKpaEmployeeService;


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PostMapping("/assign")
    public ResponseEntity<ProjectKpaEmployeeResponse> assignEmployee(@Valid @RequestBody ProjectKpaEmployeeCreateRequest request)
    {
        ProjectKpaEmployeeResponse response = projectKpaEmployeeService.assignEmployee(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping("/{id}")
    public ResponseEntity<ProjectKpaEmployeeResponse> getById(@PathVariable Long id)
    {
        return ResponseEntity.ok(projectKpaEmployeeService.getById(id));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping
    public ResponseEntity<Page<ProjectKpaEmployeeResponse>> getAssignments(@RequestParam(required = false) Long projectKpaId, @RequestParam(required = false) Long employeeId, @RequestParam(required = false) Long projectId, @RequestParam(required = false) Long departmentId,@RequestParam(defaultValue = "false") boolean activeOnly, Pageable pageable)
    {
        return ResponseEntity.ok(projectKpaEmployeeService.getAssignments(projectKpaId, employeeId, projectId, departmentId, activeOnly, pageable));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PatchMapping("/activate/{id}")
    public ResponseEntity<Void> activate(@PathVariable Long id)
    {
        projectKpaEmployeeService.activate(id);

        return ResponseEntity.noContent().build();
    }


    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PatchMapping("/deactivate/{id}")
    public ResponseEntity<Void> deactivate(@PathVariable Long id)
    {
        projectKpaEmployeeService.deactivate(id);

        return ResponseEntity.noContent().build();
    }
}