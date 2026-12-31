package com.pt.PerformanceTracker.organization.projects.serviceImpl;

import java.util.Map;
import com.pt.PerformanceTracker.common.util.DeletionGuard;
import com.pt.PerformanceTracker.organization.projects.dto.ProjectCreateRequest;
import com.pt.PerformanceTracker.organization.projects.dto.ProjectResponse;
import com.pt.PerformanceTracker.organization.projects.dto.ProjectUpdateRequest;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectEntity;
import com.pt.PerformanceTracker.organization.projects.enums.ProjectStatus;
import com.pt.PerformanceTracker.organization.projects.mapper.ProjectMapper;
import com.pt.PerformanceTracker.organization.projects.repository.ProjectRepository;
import com.pt.PerformanceTracker.organization.projects.service.ProjectService;
import com.pt.PerformanceTracker.organization.projects.specification.ProjectSpecification;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.security.access.AccessScopeService;
import com.pt.PerformanceTracker.security.service.CustomUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMapper projectMapper;
    private final AccessScopeService accessScopeService;
    private final CustomUserService customUserService;


    @Override
    public ProjectResponse createProject(
            ProjectCreateRequest request) {

        String projectName =
                request.projectName().trim();

        if (projectRepository
                .existsByProjectNameIgnoreCase(projectName)) {

            throw new IllegalArgumentException(
                    "Project already exists with name: "
                            + projectName);
        }

        validateDates(
                request.startDate(),
                request.endDate()
        );

        ProjectEntity project =
                projectMapper.toEntity(request);

        project.setProjectName(projectName);
        project.setStatus(ProjectStatus.DRAFT);

        ProjectEntity savedProject =
                projectRepository.save(project);

        return projectMapper.toResponse(savedProject);
    }


    @Override
    @Transactional(readOnly = true)
    public ProjectResponse getProjectById(
            Long projectId) {

        ProjectEntity project =
                findProjectById(projectId);

        if (!canViewProject(project)) {

            throw new AccessDeniedException(
                    "You do not have permission to view this project");
        }

        return projectMapper.toResponse(project);
    }


    @Override
    @Transactional(readOnly = true)
    public Page<ProjectResponse> getProjects(
            ProjectStatus status,
            String search,
            boolean activeOnly,
            Pageable pageable) {

        UserEntity currentUser =
                customUserService.getCurrentUser();

        Specification<ProjectEntity> specification =
                Specification.allOf(
                        ProjectSpecification.hasStatus(status),
                        ProjectSpecification.search(search),
                        ProjectSpecification.isActive(activeOnly)
                );


        /*
         * ADMIN / HR_ADMIN
         *
         * Can view all projects.
         */
        if (accessScopeService.isAdmin(currentUser)
                || accessScopeService.isHrAdmin(currentUser)) {

            return projectRepository
                    .findAll(specification, pageable)
                    .map(projectMapper::toResponse);
        }


        /*
         * MANAGER
         *
         * Restrict projects to departments
         * accessible by the authenticated manager.
         */
        if (accessScopeService.hasManagementRole(currentUser)) {

            if (currentUser.getEmployee() == null
                    || currentUser.getEmployee()
                    .getDepartmentDesignations() == null) {

                return Page.empty(pageable);
            }

            Set<Long> authorizedDepartmentIds =
                    getAuthorizedDepartmentIds(currentUser);

            if (authorizedDepartmentIds.isEmpty()) {
                return Page.empty(pageable);
            }

            specification =
                    specification.and(
                            ProjectSpecification
                                    .hasDepartmentIds(
                                            authorizedDepartmentIds)
                    );

            return projectRepository
                    .findAll(specification, pageable)
                    .map(projectMapper::toResponse);
        }


        /*
         * EMPLOYEE
         *
         * Employee can only see projects where
         * they have an ACTIVE KPA assignment.
         */
        if (currentUser.getEmployee() != null) {

            Long employeeId =
                    currentUser.getEmployee().getId();

            specification =
                    specification.and(
                            ProjectSpecification
                                    .hasEmployeeAssignment(
                                            employeeId)
                    );

            return projectRepository
                    .findAll(specification, pageable)
                    .map(projectMapper::toResponse);
        }


        return Page.empty(pageable);
    }


    @Override
    @Transactional(readOnly = true)
    public List<ProjectStatus> getAvailableStatuses(
            Long projectId) {

        ProjectEntity project =
                findProjectById(projectId);

        /*
         * Available statuses are project data.
         * Caller must have permission to view it.
         */
        if (!canViewProject(project)) {

            throw new AccessDeniedException(
                    "You do not have permission to view this project");
        }

        ProjectStatus currentStatus =
                project.getStatus();

        return switch (currentStatus) {

            case DRAFT ->
                    List.of(
                            ProjectStatus.PLANNED,
                            ProjectStatus.CANCELLED
                    );

            case PLANNED ->
                    List.of(
                            ProjectStatus.IN_PROGRESS,
                            ProjectStatus.CANCELLED
                    );

            case IN_PROGRESS ->
                    List.of(
                            ProjectStatus.ON_HOLD,
                            ProjectStatus.COMPLETED,
                            ProjectStatus.CANCELLED
                    );

            case ON_HOLD ->
                    List.of(
                            ProjectStatus.IN_PROGRESS,
                            ProjectStatus.CANCELLED
                    );

            case COMPLETED ->
                    List.of(
                            ProjectStatus.CLOSED
                    );

            case CANCELLED, CLOSED ->
                    List.of();
        };
    }


    @Override
    public ProjectResponse updateProject(
            Long projectId,
            ProjectUpdateRequest request) {

        ProjectEntity project =
                findProjectById(projectId);

        if (request.projectName() != null
                && !request.projectName().isBlank()) {

            String projectName =
                    request.projectName().trim();

            if (!project.getProjectName()
                    .equalsIgnoreCase(projectName)
                    && projectRepository
                    .existsByProjectNameIgnoreCase(projectName)) {

                throw new IllegalArgumentException(
                        "Project already exists with name: "
                                + projectName);
            }
        }

        projectMapper.updateEntity(
                request,
                project
        );

        if (project.getProjectName() != null) {
            project.setProjectName(
                    project.getProjectName().trim()
            );
        }

        validateDates(
                project.getStartDate(),
                project.getEndDate()
        );

        return projectMapper.toResponse(project);
    }


    @Override
    public ProjectResponse updateProjectStatus(
            Long projectId,
            ProjectStatus status) {

        if (status == null) {
            throw new IllegalArgumentException(
                    "Project status cannot be null");
        }

        ProjectEntity project =
                findProjectById(projectId);

        ProjectStatus currentStatus =
                project.getStatus();

        if (currentStatus == status) {
            throw new IllegalArgumentException(
                    "Project is already in status: "
                            + status);
        }

        validateStatusTransition(
                currentStatus,
                status
        );

        project.setStatus(status);

        return projectMapper.toResponse(project);
    }


    @Override
    public void activateProject(Long projectId) {

        ProjectEntity project =
                findProjectById(projectId);

        if (Boolean.TRUE.equals(
                project.getActive())) {

            throw new IllegalArgumentException(
                    "Project is already active");
        }

        project.setActive(true);
    }


    @Override
    public void deactivateProject(Long projectId) {

        ProjectEntity project =
                findProjectById(projectId);

        if (Boolean.FALSE.equals(
                project.getActive())) {

            throw new IllegalArgumentException(
                    "Project is already inactive");
        }

        project.setActive(false);
    }


    /**
     * Determines whether the current authenticated
     * user can view the supplied project.
     */
    private boolean canViewProject(
            ProjectEntity project) {

        UserEntity currentUser =
                customUserService.getCurrentUser();


        /*
         * ADMIN / HR_ADMIN
         */
        if (accessScopeService.isAdmin(currentUser)
                || accessScopeService.isHrAdmin(currentUser)) {

            return true;
        }


        /*
         * MANAGER
         *
         * A manager can view a project when at least
         * one department assigned to the project is
         * accessible to that manager.
         */
        if (accessScopeService.hasManagementRole(currentUser)) {

            if (project.getProjectDepartments() == null
                    || project.getProjectDepartments().isEmpty()) {

                return false;
            }

            return project.getProjectDepartments()
                    .stream()
                    .anyMatch(projectDepartment ->
                            accessScopeService.canAccessDepartment(
                                    currentUser,
                                    projectDepartment
                                            .getDepartment()
                                            .getId()
                            )
                    );
        }


        /*
         * EMPLOYEE
         *
         * Employee can view the project only when
         * an ACTIVE KPA employee assignment exists
         * somewhere under that project.
         *
         * We reuse the same specification used by
         * getProjects().
         */
        if (currentUser.getEmployee() != null) {

            Long employeeId =
                    currentUser.getEmployee().getId();

            Specification<ProjectEntity>
                    employeeAccess =
                    Specification
                            .where(
                                    ProjectSpecification
                                            .hasEmployeeAssignment(
                                                    employeeId
                                            )
                            )
                            .and(
                                    (root, query, cb) ->
                                            cb.equal(
                                                    root.get("id"),
                                                    project.getId()
                                            )
                            );

            return projectRepository.exists(
                    employeeAccess
            );
        }


        return false;
    }


    private ProjectEntity findProjectById(
            Long projectId) {

        return projectRepository
                .findById(projectId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Project not found with id: "
                                        + projectId));
    }


    private Set<Long> getAuthorizedDepartmentIds(
            UserEntity currentUser) {

        if (currentUser.getEmployee() == null
                || currentUser.getEmployee()
                .getDepartmentDesignations() == null) {

            return Set.of();
        }

        Set<Long> departmentIds =
                new HashSet<>();

        currentUser.getEmployee()
                .getDepartmentDesignations()
                .forEach(departmentDesignation -> {

                    if (departmentDesignation.getDepartment() != null) {

                        departmentIds.add(
                                departmentDesignation
                                        .getDepartment()
                                        .getId()
                        );
                    }
                });

        return departmentIds;
    }


    private void validateDates(
            LocalDate startDate,
            LocalDate endDate) {

        if (startDate != null
                && endDate != null
                && endDate.isBefore(startDate)) {

            throw new IllegalArgumentException(
                    "Project end date cannot be before start date");
        }
    }


    private void validateStatusTransition(
            ProjectStatus currentStatus,
            ProjectStatus newStatus) {

        boolean validTransition =
                switch (currentStatus) {

                    case DRAFT ->
                            newStatus == ProjectStatus.PLANNED
                                    || newStatus == ProjectStatus.CANCELLED;

                    case PLANNED ->
                            newStatus == ProjectStatus.IN_PROGRESS
                                    || newStatus == ProjectStatus.CANCELLED;

                    case IN_PROGRESS ->
                            newStatus == ProjectStatus.ON_HOLD
                                    || newStatus == ProjectStatus.COMPLETED
                                    || newStatus == ProjectStatus.CANCELLED;

                    case ON_HOLD ->
                            newStatus == ProjectStatus.IN_PROGRESS
                                    || newStatus == ProjectStatus.CANCELLED;

                    case COMPLETED ->
                            newStatus == ProjectStatus.CLOSED;

                    case CANCELLED, CLOSED ->
                            false;
                };

        if (!validTransition) {

            throw new IllegalArgumentException(
                    "Invalid project status transition from "
                            + currentStatus
                            + " to "
                            + newStatus);
        }
    }

    @Override
    public void deleteProject(Long projectId) {

        ProjectEntity project = findProjectById(projectId);

        DeletionGuard.requireUnused("Project", Map.of("departments", projectRepository.countDepartmentLinks(projectId)));

        projectRepository.delete(project);
        projectRepository.flush();
    }
}
