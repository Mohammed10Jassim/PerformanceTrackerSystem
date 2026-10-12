package com.pt.PerformanceTracker.organization.projects.serviceImpl;

import com.pt.PerformanceTracker.organization.department.entity.DepartmentEntity;
import com.pt.PerformanceTracker.organization.department.repository.DepartmentRepository;
import com.pt.PerformanceTracker.organization.projects.dto.ProjectDepartmentCreateRequest;
import com.pt.PerformanceTracker.organization.projects.dto.ProjectDepartmentResponse;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectDepartmentEntity;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectEntity;
import com.pt.PerformanceTracker.organization.projects.enums.ProjectStatus;
import com.pt.PerformanceTracker.organization.projects.mapper.ProjectDepartmentMapper;
import com.pt.PerformanceTracker.organization.projects.repository.ProjectDepartmentRepository;
import com.pt.PerformanceTracker.organization.projects.repository.ProjectRepository;
import com.pt.PerformanceTracker.organization.projects.service.ProjectDepartmentService;
import com.pt.PerformanceTracker.organization.projects.specification.ProjectDepartmentSpecification;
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

import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectDepartmentServiceImpl implements ProjectDepartmentService {

    private final ProjectDepartmentRepository projectDepartmentRepository;
    private final ProjectRepository projectRepository;
    private final DepartmentRepository departmentRepository;
    private final ProjectDepartmentMapper projectDepartmentMapper;

    private final AccessScopeService accessScopeService;
    private final CustomUserService customUserService;


    @Override
    public ProjectDepartmentResponse assignDepartmentToProject(
            ProjectDepartmentCreateRequest request) {

        ProjectEntity project =
                projectRepository.findById(request.projectId())
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project not found with id: "
                                                + request.projectId()));

        if (!Boolean.TRUE.equals(project.getActive())) {
            throw new IllegalArgumentException(
                    "Cannot assign a department to an inactive project");
        }

        DepartmentEntity department =
                departmentRepository.findById(request.departmentId())
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Department not found with id: "
                                                + request.departmentId()));

        if (!Boolean.TRUE.equals(department.getActive())) {
            throw new IllegalArgumentException(
                    "Cannot assign an inactive department to a project");
        }

        /*
         * Validate that the current user has access
         * to the department being assigned.
         */
        accessScopeService.validateDepartmentAccess(
                request.departmentId());

        boolean exists =
                projectDepartmentRepository
                        .existsByProjectIdAndDepartmentId(
                                request.projectId(),
                                request.departmentId());

        if (exists) {
            throw new IllegalArgumentException(
                    "Department is already assigned to this project");
        }

        ProjectDepartmentEntity mapping =
                ProjectDepartmentEntity.builder()
                        .project(project)
                        .department(department)
                        .build();

        ProjectDepartmentEntity saved =
                projectDepartmentRepository.save(mapping);

        return projectDepartmentMapper.toResponse(saved);
    }


    @Override
    @Transactional(readOnly = true)
    public ProjectDepartmentResponse getById(Long id) {

        ProjectDepartmentEntity mapping =
                projectDepartmentRepository.findById(id)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project department mapping not found with id: "
                                                + id));

        validateReadAccess(mapping);

        return projectDepartmentMapper.toResponse(mapping);
    }


    @Override
    @Transactional(readOnly = true)
    public Page<ProjectDepartmentResponse> getProjectDepartments(
            Long projectId,
            Long departmentId,
            ProjectStatus projectStatus,
            boolean activeOnly,
            Pageable pageable) {

        UserEntity currentUser =
                customUserService.getCurrentUser();

        Specification<ProjectDepartmentEntity> specification =
                Specification
                        .where(ProjectDepartmentSpecification
                                .hasProjectId(projectId))
                        .and(ProjectDepartmentSpecification
                                .hasDepartmentId(departmentId))
                        .and(ProjectDepartmentSpecification
                                .hasProjectStatus(projectStatus))
                        .and(ProjectDepartmentSpecification
                                .isActive(activeOnly));


        /*
         * ADMIN
         *
         * Can view all project-department mappings.
         */
        if (accessScopeService.isAdmin(currentUser)) {

            return projectDepartmentRepository
                    .findAll(specification, pageable)
                    .map(projectDepartmentMapper::toResponse);
        }


        /*
         * HR_ADMIN
         *
         * Can view all project-department mappings.
         */
        if (accessScopeService.isHrAdmin(currentUser)) {

            return projectDepartmentRepository
                    .findAll(specification, pageable)
                    .map(projectDepartmentMapper::toResponse);
        }


        /*
         * MANAGER
         *
         * Can view mappings belonging to
         * departments within their scope.
         */
        if (accessScopeService.hasManagementRole(currentUser)) {

            if (departmentId != null) {

                /*
                 * A supplied departmentId is a filter,
                 * but it must also be authorized.
                 */
                accessScopeService
                        .validateDepartmentAccess(departmentId);

            } else {

                Set<Long> authorizedDepartmentIds =
                        getAuthorizedDepartmentIds(currentUser);

                if (authorizedDepartmentIds.isEmpty()) {
                    return Page.empty(pageable);
                }

                specification =
                        specification.and(
                                ProjectDepartmentSpecification
                                        .hasDepartmentIds(
                                                authorizedDepartmentIds));
            }

            return projectDepartmentRepository
                    .findAll(specification, pageable)
                    .map(projectDepartmentMapper::toResponse);
        }


        /*
         * EMPLOYEE
         *
         * Employee can only see project-department mappings
         * where they have an ACTIVE KPA assignment somewhere
         * under that project department.
         */
        if (currentUser.getEmployee() != null) {

            Long employeeId =
                    currentUser.getEmployee().getId();

            specification =
                    specification.and(
                            ProjectDepartmentSpecification
                                    .hasEmployeeAssignment(employeeId));

            return projectDepartmentRepository
                    .findAll(specification, pageable)
                    .map(projectDepartmentMapper::toResponse);
        }


        return Page.empty(pageable);
    }


    @Override
    public void activate(Long id) {

        ProjectDepartmentEntity mapping =
                projectDepartmentRepository.findById(id)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project department mapping not found with id: "
                                                + id));

        /*
         * Validate department access.
         */
        accessScopeService.validateDepartmentAccess(
                mapping.getDepartment().getId());

        if (Boolean.TRUE.equals(mapping.getActive())) {
            throw new IllegalArgumentException(
                    "Project department mapping is already active");
        }

        if (!Boolean.TRUE.equals(
                mapping.getProject().getActive())) {

            throw new IllegalArgumentException(
                    "Cannot activate mapping because the project is inactive");
        }

        if (!Boolean.TRUE.equals(
                mapping.getDepartment().getActive())) {

            throw new IllegalArgumentException(
                    "Cannot activate mapping because the department is inactive");
        }

        mapping.setActive(true);
    }


    @Override
    public void deactivate(Long id) {

        ProjectDepartmentEntity mapping =
                projectDepartmentRepository.findById(id)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project department mapping not found with id: "
                                                + id));

        /*
         * Validate department access.
         */
        accessScopeService.validateDepartmentAccess(
                mapping.getDepartment().getId());

        if (Boolean.FALSE.equals(mapping.getActive())) {
            throw new IllegalArgumentException(
                    "Project department mapping is already inactive");
        }

        mapping.setActive(false);
    }


    /**
     * Validates access to a single project-department mapping.
     */
    private void validateReadAccess(
            ProjectDepartmentEntity mapping) {

        UserEntity currentUser =
                customUserService.getCurrentUser();


        /*
         * ADMIN
         */
        if (accessScopeService.isAdmin(currentUser)) {
            return;
        }


        /*
         * HR_ADMIN
         */
        if (accessScopeService.isHrAdmin(currentUser)) {
            return;
        }


        /*
         * MANAGER
         */
        if (accessScopeService.hasManagementRole(currentUser)) {

            accessScopeService.validateDepartmentAccess(
                    mapping.getDepartment().getId());

            return;
        }


        /*
         * EMPLOYEE
         *
         * Reuse the same specification used by
         * the employee list API.
         */
        if (currentUser.getEmployee() != null) {

            Long employeeId =
                    currentUser.getEmployee().getId();

            Specification<ProjectDepartmentEntity>
                    employeeAccess =
                    Specification
                            .where(ProjectDepartmentSpecification
                                    .hasEmployeeAssignment(employeeId))
                            .and((root, query, criteriaBuilder) ->
                                    criteriaBuilder.equal(
                                            root.get("id"),
                                            mapping.getId()
                                    ));

            boolean hasAccess =
                    projectDepartmentRepository
                            .exists(employeeAccess);

            if (hasAccess) {
                return;
            }
        }


        throw new AccessDeniedException(
                "You do not have permission to access this project department");
    }


    /**
     * Gets all departments that the manager
     * is authorized to access.
     */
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
                                        .getId());
                    }
                });

        return departmentIds;
    }
}
