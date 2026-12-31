package com.pt.PerformanceTracker.performance.kpaEmployee.controller;

import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import com.pt.PerformanceTracker.performance.kpaEmployee.dto.ProjectKpaEmployeeUpdateRequest;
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
    public ResponseEntity<Page<ProjectKpaEmployeeResponse>> getAssignments(@RequestParam(required = false) Long projectKpaId, @RequestParam(required = false) Long employeeId, @RequestParam(required = false) Long projectId, @RequestParam(required = false) Long departmentId,@RequestParam(defaultValue = "false") boolean activeOnly, @ParameterObject Pageable pageable)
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

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @Operation(summary = "Change the employee or KPA of an assignment without tasks", description = "Returns 409 once the assignment has tasks. MANAGER: own department only.")
    @PatchMapping("/update/{id}")
    public ResponseEntity<ProjectKpaEmployeeResponse> update(@PathVariable Long id, @Valid @RequestBody ProjectKpaEmployeeUpdateRequest request)
    {
        return ResponseEntity.ok(projectKpaEmployeeService.update(id, request));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @Operation(summary = "Permanently delete a KPA assignment", description = "Removes the row from the database. Returns 409 while other records still use it.")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id)
    {
        projectKpaEmployeeService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
