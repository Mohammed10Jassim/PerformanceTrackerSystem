package com.pt.PerformanceTracker.performance.kpaTask.controller;

import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import com.pt.PerformanceTracker.performance.kpaTask.dto.ProjectKpaTaskCreateRequest;
import com.pt.PerformanceTracker.performance.kpaTask.dto.ProjectKpaTaskResponse;
import com.pt.PerformanceTracker.performance.kpaTask.dto.ProjectKpaTaskUpdateRequest;
import com.pt.PerformanceTracker.performance.kpaTask.entity.TaskStatus;
import com.pt.PerformanceTracker.performance.kpaTask.service.ProjectKpaTaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/project-kpa-tasks")
@RequiredArgsConstructor
public class ProjectKpaTaskController
{
    private final ProjectKpaTaskService projectKpaTaskService;

    /*
     * EMPLOYEE may create tasks on their own KPA assignment only;
     * ownership is enforced in the service.
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @PostMapping("/create")
    public ResponseEntity<ProjectKpaTaskResponse> createTask(@Valid @RequestBody ProjectKpaTaskCreateRequest request)
    {
        ProjectKpaTaskResponse response = projectKpaTaskService.createTask(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping("/{taskId}")
    public ResponseEntity<ProjectKpaTaskResponse> getTaskById(@PathVariable Long taskId)
    {
        return ResponseEntity.ok(projectKpaTaskService.getTaskById(taskId));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @GetMapping
    public ResponseEntity<Page<ProjectKpaTaskResponse>> getTasks(@RequestParam(required = false) Long assignmentId, @RequestParam(required = false) Long employeeId, @RequestParam(required = false) Long projectId, @RequestParam(required = false) Long departmentId, @RequestParam(required = false) TaskStatus status, @RequestParam(required = false) String search, @RequestParam(defaultValue = "false") boolean activeOnly, @ParameterObject Pageable pageable)
    {
        return ResponseEntity.ok(projectKpaTaskService.getTasks(assignmentId, employeeId, projectId, departmentId, status, search, activeOnly, pageable));
    }

    /*
     * EMPLOYEE may update the status of tasks on their own KPA assignment only;
     * ownership and the status-only restriction are enforced in the service.
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @PatchMapping("/update/{taskId}")
    public ResponseEntity<ProjectKpaTaskResponse> updateTask(@PathVariable Long taskId, @Valid @RequestBody ProjectKpaTaskUpdateRequest request)
    {
        return ResponseEntity.ok(projectKpaTaskService.updateTask(taskId, request));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PatchMapping("/activate/{taskId}")
    public ResponseEntity<Void> activateTask(@PathVariable Long taskId)
    {
        projectKpaTaskService.activateTask(taskId);
        return ResponseEntity.noContent().build();
    }
    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @PatchMapping("/deactivate/{taskId}")
    public ResponseEntity<Void> deactivateTask(@PathVariable Long taskId)
    {
        projectKpaTaskService.deactivateTask(taskId);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN')")
    @Operation(summary = "Permanently delete a task", description = "Removes the row from the database and recalculates the completion percentage.")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id)
    {
        projectKpaTaskService.deleteTask(id);
        return ResponseEntity.noContent().build();
    }
}
