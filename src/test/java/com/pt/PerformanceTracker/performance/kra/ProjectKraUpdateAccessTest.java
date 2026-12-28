package com.pt.PerformanceTracker.performance.kra;

import com.pt.PerformanceTracker.organization.department.entity.DepartmentEntity;
import com.pt.PerformanceTracker.organization.projects.dto.ProjectDepartmentCreateRequest;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectDepartmentEntity;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectEntity;
import com.pt.PerformanceTracker.organization.projects.repository.ProjectDepartmentRepository;
import com.pt.PerformanceTracker.organization.projects.service.ProjectDepartmentService;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.performance.kra.controller.ProjectKraController;
import com.pt.PerformanceTracker.performance.kra.dto.ProjectKraResponse;
import com.pt.PerformanceTracker.performance.kra.dto.ProjectKraUpdateRequest;
import com.pt.PerformanceTracker.performance.kra.entity.ProjectKraEntity;
import com.pt.PerformanceTracker.performance.kra.mapper.ProjectKraMapper;
import com.pt.PerformanceTracker.performance.kra.repository.ProjectKraRepository;
import com.pt.PerformanceTracker.performance.kra.serviceImpl.ProjectKraServiceImpl;
import com.pt.PerformanceTracker.security.access.AccessScopeServiceImpl;
import com.pt.PerformanceTracker.security.service.CustomUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Who may change what on a KRA: real controller role check, access scope and service rules. */
class ProjectKraUpdateAccessTest
{
    private static final long KRA_ID = 1L;
    private static final long OWN_DEPARTMENT = 10L;
    private static final long OTHER_DEPARTMENT = 20L;
    private static final long PROJECT_A = 100L;
    private static final long PROJECT_B = 200L;

    @Configuration
    @EnableMethodSecurity
    static class MethodSecurityConfig
    {
    }

    private final ProjectKraRepository kraRepository = mock(ProjectKraRepository.class);
    private final ProjectDepartmentRepository projectDepartmentRepository = mock(ProjectDepartmentRepository.class);
    private final ProjectDepartmentService projectDepartmentService = mock(ProjectDepartmentService.class);
    private final CustomUserService customUserService = mock(CustomUserService.class);

    private AnnotationConfigApplicationContext context;
    private ProjectKraController controller;
    private ProjectKraEntity kra;

    @BeforeEach
    void setUp()
    {
        var service = new ProjectKraServiceImpl(kraRepository, projectDepartmentRepository, projectDepartmentService,
                Mappers.getMapper(ProjectKraMapper.class), new AccessScopeServiceImpl(customUserService), customUserService);
        context = new AnnotationConfigApplicationContext();
        context.register(MethodSecurityConfig.class);
        context.registerBean(ProjectKraController.class, () -> new ProjectKraController(service));
        context.refresh();
        controller = context.getBean(ProjectKraController.class);

        // The user belongs to OWN_DEPARTMENT only.
        var membership = mock(com.pt.PerformanceTracker.organization.departmentDesignation.entity.DepartmentDesignationEntity.class, RETURNS_DEEP_STUBS);
        when(membership.getDepartment().getId()).thenReturn(OWN_DEPARTMENT);
        UserEntity user = mock(UserEntity.class, RETURNS_DEEP_STUBS);
        when(user.getEmployee().getDepartmentDesignations()).thenReturn(Set.of(membership));
        when(customUserService.getCurrentUser()).thenReturn(user);

        kra = ProjectKraEntity.builder().projectDepartment(mapping(1000L, PROJECT_A, OWN_DEPARTMENT))
                .kraName("Quality").description("old").build();
        kra.setId(KRA_ID);
        when(kraRepository.findById(KRA_ID)).thenReturn(Optional.of(kra));
        when(kraRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
        context.close();
    }

    @Test
    void employeeCannotUpdate()
    {
        loginAs("EMPLOYEE");

        assertThrows(AccessDeniedException.class, () -> update("New", null, null, null));
        verifyNoInteractions(kraRepository);
    }

    @Test
    void requestWithoutIdsStillUpdatesOnlyNameAndDescription()
    {
        loginAs("MANAGER");

        ProjectKraResponse response = update("New", "new", null, null);

        assertEquals("New", response.kraName());
        assertEquals("new", response.description());
        assertEquals(1000L, response.projectDepartmentId());
        verifyNoInteractions(projectDepartmentRepository);
    }

    @Test
    void managerMovesKraToAnotherProjectOfOwnDepartment()
    {
        loginAs("MANAGER");
        mapping(2000L, PROJECT_B, OWN_DEPARTMENT);

        // Echoing the unchanged department back is allowed.
        ProjectKraResponse response = update("New", "new", PROJECT_B, OWN_DEPARTMENT);

        assertEquals(PROJECT_B, response.projectId());
        assertEquals(OWN_DEPARTMENT, response.departmentId());
        assertEquals("New", response.kraName());
    }

    @Test
    void managerCannotUseProjectNotAssignedToOwnDepartment()
    {
        loginAs("MANAGER");
        mapping(2000L, PROJECT_B, OTHER_DEPARTMENT);

        assertThrows(IllegalArgumentException.class, () -> update(null, null, PROJECT_B, null));
        assertUnchanged();
        verifyNoInteractions(projectDepartmentService);
    }

    @Test
    void managerCannotChangeDepartment()
    {
        loginAs("MANAGER");
        mapping(2000L, PROJECT_A, OTHER_DEPARTMENT);

        assertThrows(AccessDeniedException.class, () -> update("New", null, null, OTHER_DEPARTMENT));
        assertUnchanged();
    }

    @Test
    void managerCannotUpdateKraOfAnotherDepartment()
    {
        loginAs("MANAGER");
        kra.setProjectDepartment(mapping(2000L, PROJECT_A, OTHER_DEPARTMENT));

        assertThrows(AccessDeniedException.class, () -> update("New", null, null, null));
        assertUnchanged();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "HR_ADMIN"})
    void adminsUpdateEverything(String role)
    {
        loginAs(role);
        mapping(2000L, PROJECT_B, OTHER_DEPARTMENT);

        ProjectKraResponse response = update("New", "new", PROJECT_B, OTHER_DEPARTMENT);

        assertEquals(PROJECT_B, response.projectId());
        assertEquals(OTHER_DEPARTMENT, response.departmentId());
        assertEquals("New", response.kraName());
        assertEquals("new", response.description());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "HR_ADMIN"})
    void adminMoveAssignsDepartmentToProjectWhenMissing(String role)
    {
        loginAs(role);
        when(projectDepartmentService.assignDepartmentToProject(any())).thenAnswer(invocation -> {
            mapping(2000L, PROJECT_A, OTHER_DEPARTMENT);
            return null;
        });

        ProjectKraResponse response = update(null, null, null, OTHER_DEPARTMENT);

        assertEquals(PROJECT_A, response.projectId());
        assertEquals(OTHER_DEPARTMENT, response.departmentId());
        verify(projectDepartmentService).assignDepartmentToProject(new ProjectDepartmentCreateRequest(PROJECT_A, OTHER_DEPARTMENT));
    }

    @Test
    void moveIsRejectedWhenTargetAlreadyHasTheName()
    {
        loginAs("ADMIN");
        mapping(2000L, PROJECT_B, OWN_DEPARTMENT);
        when(kraRepository.existsByProjectDepartmentIdAndKraNameIgnoreCase(2000L, "Quality")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> update(null, null, PROJECT_B, null));
        assertUnchanged();
    }

    @Test
    void moveIsRejectedWhenTargetProjectIsInactive()
    {
        loginAs("ADMIN");
        mapping(2000L, PROJECT_B, OWN_DEPARTMENT).getProject().setActive(false);

        assertThrows(IllegalStateException.class, () -> update(null, null, PROJECT_B, null));
        assertUnchanged();
    }

    private ProjectKraResponse update(String name, String description, Long projectId, Long departmentId)
    {
        return controller.updateKra(KRA_ID, new ProjectKraUpdateRequest(name, description, projectId, departmentId)).getBody();
    }

    private void assertUnchanged()
    {
        assertEquals("Quality", kra.getKraName());
        verify(kraRepository, never()).save(any());
    }

    private void loginAs(String role)
    {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("user", null, "ROLE_" + role));
        when(customUserService.hasRole(role)).thenReturn(true);
    }

    private ProjectDepartmentEntity mapping(long id, long projectId, long departmentId)
    {
        ProjectEntity project = new ProjectEntity();
        project.setId(projectId);
        DepartmentEntity department = new DepartmentEntity();
        department.setId(departmentId);
        ProjectDepartmentEntity mapping = ProjectDepartmentEntity.builder().project(project).department(department).build();
        mapping.setId(id);
        when(projectDepartmentRepository.findByProjectIdAndDepartmentId(projectId, departmentId)).thenReturn(Optional.of(mapping));
        when(projectDepartmentRepository.existsByProjectIdAndDepartmentId(projectId, departmentId)).thenReturn(true);
        return mapping;
    }
}
