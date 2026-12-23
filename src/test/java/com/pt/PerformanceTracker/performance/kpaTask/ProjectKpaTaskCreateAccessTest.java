package com.pt.PerformanceTracker.performance.kpaTask;

import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.performance.kpaEmployee.entity.ProjectKpaEmployeeEntity;
import com.pt.PerformanceTracker.performance.kpaEmployee.repository.ProjectKpaEmployeeRepository;
import com.pt.PerformanceTracker.performance.kpaTask.controller.ProjectKpaTaskController;
import com.pt.PerformanceTracker.performance.kpaTask.dto.ProjectKpaTaskCreateRequest;
import com.pt.PerformanceTracker.performance.kpaTask.entity.ProjectKpaTaskEntity;
import com.pt.PerformanceTracker.performance.kpaTask.entity.TaskStatus;
import com.pt.PerformanceTracker.performance.kpaTask.repository.ProjectKpaTaskRepository;
import com.pt.PerformanceTracker.performance.kpaTask.service.ProjectKpaTaskService;
import com.pt.PerformanceTracker.performance.kpaTask.serviceImpl.ProjectKpaTaskServiceImpl;
import com.pt.PerformanceTracker.security.access.AccessScopeService;
import com.pt.PerformanceTracker.security.service.CustomUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Who may create a task: the real controller role check plus the service ownership rules. */
class ProjectKpaTaskCreateAccessTest
{
    private static final long ASSIGNMENT_ID = 10L;
    private static final long EMPLOYEE_ID = 5L;

    @Configuration
    @EnableMethodSecurity
    static class MethodSecurityConfig
    {
    }

    private final ProjectKpaTaskRepository taskRepository = mock(ProjectKpaTaskRepository.class);
    private final ProjectKpaEmployeeRepository assignmentRepository = mock(ProjectKpaEmployeeRepository.class);
    private final CustomUserService customUserService = mock(CustomUserService.class);
    private final AccessScopeService accessScopeService = mock(AccessScopeService.class);
    private final ProjectKpaTaskCreateRequest request = new ProjectKpaTaskCreateRequest(ASSIGNMENT_ID, " Write report ", "desc");

    private AnnotationConfigApplicationContext context;
    private ProjectKpaTaskController controller;

    @BeforeEach
    void setUp()
    {
        ProjectKpaTaskService service = new ProjectKpaTaskServiceImpl(taskRepository, assignmentRepository, customUserService, accessScopeService);
        context = new AnnotationConfigApplicationContext();
        context.register(MethodSecurityConfig.class);
        context.registerBean(ProjectKpaTaskController.class, () -> new ProjectKpaTaskController(service));
        context.refresh();
        controller = context.getBean(ProjectKpaTaskController.class);

        UserEntity user = mock(UserEntity.class, RETURNS_DEEP_STUBS);
        when(user.getEmployee().getId()).thenReturn(EMPLOYEE_ID);
        when(customUserService.getCurrentUser()).thenReturn(user);
        when(taskRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
        context.close();
    }

    @Test
    void employeeCreatesTaskOnOwnAssignment()
    {
        loginAs("EMPLOYEE");
        assignmentOwnedBy(EMPLOYEE_ID);

        var response = controller.createTask(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals("Write report", response.getBody().taskName());
        verify(taskRepository).save(any());
    }

    @Test
    void employeeCannotCreateTaskOnSomeoneElsesAssignment()
    {
        loginAs("EMPLOYEE");
        assignmentOwnedBy(99L);

        assertThrows(AccessDeniedException.class, () -> controller.createTask(request));
        verify(taskRepository, never()).save(any());
    }

    @Test
    void userWithoutAnApplicationRoleIsDenied()
    {
        loginAs("OTHER");
        assignmentOwnedBy(EMPLOYEE_ID);

        assertThrows(AccessDeniedException.class, () -> controller.createTask(request));
        verifyNoInteractions(assignmentRepository);
    }

    @Test
    void employeeCannotReactivateDeactivatedTaskByCreatingItAgain()
    {
        loginAs("EMPLOYEE");
        ProjectKpaTaskEntity inactive = inactiveTask(assignmentOwnedBy(EMPLOYEE_ID));

        assertThrows(IllegalArgumentException.class, () -> controller.createTask(request));
        assertFalse(inactive.getActive());
    }

    @Test
    void managerStillReactivatesDeactivatedTask()
    {
        loginAs("MANAGER");
        when(accessScopeService.hasManagementRole(any())).thenReturn(true);
        ProjectKpaTaskEntity inactive = inactiveTask(assignmentOwnedBy(99L));

        controller.createTask(request);

        assertTrue(inactive.getActive());
    }

    private void loginAs(String role)
    {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("user", null, "ROLE_" + role));
    }

    private ProjectKpaEmployeeEntity assignmentOwnedBy(long employeeId)
    {
        ProjectKpaEmployeeEntity assignment = mock(ProjectKpaEmployeeEntity.class, RETURNS_DEEP_STUBS);
        when(assignment.getId()).thenReturn(ASSIGNMENT_ID);
        when(assignment.getActive()).thenReturn(true);
        when(assignment.getProjectKpa().getActive()).thenReturn(true);
        when(assignment.getEmployee().getId()).thenReturn(employeeId);
        when(assignmentRepository.findById(ASSIGNMENT_ID)).thenReturn(Optional.of(assignment));
        return assignment;
    }

    private ProjectKpaTaskEntity inactiveTask(ProjectKpaEmployeeEntity assignment)
    {
        ProjectKpaTaskEntity task = ProjectKpaTaskEntity.builder()
                .kpaEmployeeAssignment(assignment).taskName("Write report").status(TaskStatus.PENDING).build();
        task.setActive(false);
        when(taskRepository.findByKpaEmployeeAssignmentIdAndTaskNameIgnoreCase(ASSIGNMENT_ID, "Write report"))
                .thenReturn(Optional.of(task));
        return task;
    }
}
