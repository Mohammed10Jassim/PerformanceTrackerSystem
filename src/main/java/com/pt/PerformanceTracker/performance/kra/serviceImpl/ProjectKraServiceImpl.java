package com.pt.PerformanceTracker.performance.kra.serviceImpl;


import java.util.Map;
import com.pt.PerformanceTracker.common.util.DeletionGuard;
import com.pt.PerformanceTracker.organization.projects.dto.ProjectDepartmentCreateRequest;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectDepartmentEntity;
import com.pt.PerformanceTracker.organization.projects.repository.ProjectDepartmentRepository;
import com.pt.PerformanceTracker.organization.projects.service.ProjectDepartmentService;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.performance.kra.dto.ProjectKraCreateRequest;
import com.pt.PerformanceTracker.performance.kra.dto.ProjectKraResponse;
import com.pt.PerformanceTracker.performance.kra.dto.ProjectKraUpdateRequest;
import com.pt.PerformanceTracker.performance.kra.entity.ProjectKraEntity;
import com.pt.PerformanceTracker.performance.kra.mapper.ProjectKraMapper;
import com.pt.PerformanceTracker.performance.kra.repository.ProjectKraRepository;
import com.pt.PerformanceTracker.performance.kra.service.ProjectKraService;
import com.pt.PerformanceTracker.performance.kra.specification.ProjectKraSpecification;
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
public class ProjectKraServiceImpl implements ProjectKraService {

    private final ProjectKraRepository projectKraRepository;
    private final ProjectDepartmentRepository projectDepartmentRepository;
    private final ProjectDepartmentService projectDepartmentService;
    private final ProjectKraMapper projectKraMapper;
    private final AccessScopeService accessScopeService;
    private final CustomUserService customUserService;


    @Override
    public ProjectKraResponse createKra(ProjectKraCreateRequest request) {

        ProjectDepartmentEntity projectDepartment =
                projectDepartmentRepository.findById(
                                request.projectDepartmentId())
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project department not found with id: "
                                                + request.projectDepartmentId()));

        Long departmentId =
                projectDepartment.getDepartment().getId();

        /*
         * ADMIN / HR_ADMIN / MANAGER
         * department-level authorization
         */
        accessScopeService.validateDepartmentAccess(departmentId);

        /*
         * Project department must be active.
         */
        if (!Boolean.TRUE.equals(projectDepartment.getActive())) {
            throw new IllegalStateException(
                    "Project department is inactive");
        }

        /*
         * Parent project must be active.
         */
        if (!Boolean.TRUE.equals(
                projectDepartment.getProject().getActive())) {

            throw new IllegalStateException(
                    "Project is inactive");
        }

        /*
         * Check duplicate KRA name inside the same
         * project department.
         */
        if (projectKraRepository
                .existsByProjectDepartmentIdAndKraNameIgnoreCase(
                        request.projectDepartmentId(),
                        request.kraName())) {

            throw new IllegalArgumentException(
                    "KRA already exists for this project department");
        }

        /*
         * Create entity manually because the current
         * ProjectKraMapper only contains toResponse().
         */
        ProjectKraEntity projectKra =
                new ProjectKraEntity();

        projectKra.setProjectDepartment(projectDepartment);
        projectKra.setKraName(request.kraName());
        projectKra.setDescription(request.description());
        projectKra.setActive(true);

        ProjectKraEntity savedKra =
                projectKraRepository.save(projectKra);

        return projectKraMapper.toResponse(savedKra);
    }


    @Override
    @Transactional(readOnly = true)
    public ProjectKraResponse getKraById(Long kraId) {

        ProjectKraEntity kra =
                projectKraRepository.findById(kraId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project KRA not found with id: "
                                                + kraId));

        validateReadAccess(kra);

        return projectKraMapper.toResponse(kra);
    }


    @Override
    @Transactional(readOnly = true)
    public Page<ProjectKraResponse> getProjectKras(
            Long projectDepartmentId,
            Long projectId,
            Long departmentId,
            Long employeeId,
            String search,
            boolean activeOnly,
            Pageable pageable) {

        UserEntity currentUser =
                customUserService.getCurrentUser();

        Specification<ProjectKraEntity> specification =
                Specification
                        .where(ProjectKraSpecification
                                .hasProjectDepartmentId(
                                        projectDepartmentId))
                        .and(ProjectKraSpecification
                                .hasProjectId(projectId))
                        .and(ProjectKraSpecification
                                .hasDepartmentId(departmentId))
                        .and(ProjectKraSpecification
                                .isActive(activeOnly))
                        .and(ProjectKraSpecification
                                .search(search));


        /*
         * ADMIN
         *
         * Can view all KRAs.
         */
        if (accessScopeService.isAdmin(currentUser)) {

            specification =
                    specification.and(
                            ProjectKraSpecification
                                    .hasEmployeeAssignment(employeeId));

            return projectKraRepository
                    .findAll(specification, pageable)
                    .map(projectKraMapper::toResponse);
        }


        /*
         * HR_ADMIN
         *
         * Can view all KRAs.
         */
        if (accessScopeService.isHrAdmin(currentUser)) {

            specification =
                    specification.and(
                            ProjectKraSpecification
                                    .hasEmployeeAssignment(employeeId));

            return projectKraRepository
                    .findAll(specification, pageable)
                    .map(projectKraMapper::toResponse);
        }


        /*
         * MANAGER
         *
         * Can view KRAs belonging to departments
         * they are authorized to access.
         */
        if (accessScopeService.hasManagementRole(currentUser)) {

            /*
             * If a specific department was supplied,
             * validate that the manager can access it.
             */
            if (departmentId != null) {

                accessScopeService
                        .validateDepartmentAccess(departmentId);

            } else {

                /*
                 * No department filter supplied.
                 *
                 * Restrict results to the manager's
                 * authorized departments.
                 */
                Set<Long> departmentIds =
                        getAuthorizedDepartmentIds(currentUser);

                if (departmentIds.isEmpty()) {
                    return Page.empty(pageable);
                }

                specification =
                        specification.and(
                                ProjectKraSpecification
                                        .hasDepartmentIds(departmentIds));
            }

            specification =
                    specification.and(
                            ProjectKraSpecification
                                    .hasEmployeeAssignment(employeeId));

            return projectKraRepository
                    .findAll(specification, pageable)
                    .map(projectKraMapper::toResponse);
        }


        /*
         * EMPLOYEE
         *
         * The employeeId filter is ignored: an employee must not
         * look up what a colleague is assigned to.
         */
        if (currentUser.getEmployee() != null) {

            specification =
                    specification.and(employeeScope(currentUser));

            return projectKraRepository
                    .findAll(specification, pageable)
                    .map(projectKraMapper::toResponse);
        }


        /*
         * No recognized access scope.
         */
        return Page.empty(pageable);
    }



    @Override
    public ProjectKraResponse updateKra(
            Long kraId,
            ProjectKraUpdateRequest request) {

        ProjectKraEntity kra =
                projectKraRepository.findById(kraId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project KRA not found with id: "
                                                + kraId));

        Long departmentId =
                kra.getProjectDepartment()
                        .getDepartment()
                        .getId();

        /*
         * Only users with department access can update.
         */
        accessScopeService.validateDepartmentAccess(departmentId);

        /*
         * The project department the KRA will belong to after the update.
         * Same as the current one unless a move was requested.
         */
        ProjectDepartmentEntity targetProjectDepartment =
                resolveTargetProjectDepartment(kra, request);

        boolean moved =
                !targetProjectDepartment.getId()
                        .equals(kra.getProjectDepartment().getId());

        /*
         * Parent project department must be active.
         */
        if (!Boolean.TRUE.equals(
                targetProjectDepartment.getActive())) {

            throw new IllegalStateException(
                    "Project department is inactive");
        }

        /*
         * Parent project must be active.
         */
        if (!Boolean.TRUE.equals(
                targetProjectDepartment
                        .getProject()
                        .getActive())) {

            throw new IllegalStateException(
                    "Project is inactive");
        }


        boolean renamed =
                request.kraName() != null
                        && !request.kraName().isBlank()
                        && !request.kraName()
                        .equalsIgnoreCase(kra.getKraName());

        String targetName =
                renamed ? request.kraName() : kra.getKraName();

        /*
         * The name must be unique inside the target project department,
         * so check it when the KRA is renamed or moved.
         */
        if ((renamed || moved)
                && projectKraRepository
                .existsByProjectDepartmentIdAndKraNameIgnoreCase(
                        targetProjectDepartment.getId(),
                        targetName)) {

            throw new IllegalArgumentException(
                    "KRA already exists for this project department");
        }

        kra.setKraName(targetName);
        kra.setProjectDepartment(targetProjectDepartment);


        /*
         * PATCH-style update:
         * update description only when supplied.
         */
        if (request.description() != null) {
            kra.setDescription(request.description());
        }

        ProjectKraEntity updatedKra =
                projectKraRepository.save(kra);

        return projectKraMapper.toResponse(updatedKra);
    }


    @Override
    public void activateKra(Long kraId) {

        ProjectKraEntity kra =
                projectKraRepository.findById(kraId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project KRA not found with id: "
                                                + kraId));

        Long departmentId =
                kra.getProjectDepartment()
                        .getDepartment()
                        .getId();

        accessScopeService.validateDepartmentAccess(departmentId);

        if (Boolean.TRUE.equals(kra.getActive())) {
            throw new IllegalStateException(
                    "Project KRA is already active");
        }

        /*
         * Parent project department must be active.
         */
        if (!Boolean.TRUE.equals(
                kra.getProjectDepartment().getActive())) {

            throw new IllegalStateException(
                    "Cannot activate KRA because project department is inactive");
        }

        /*
         * Parent project must be active.
         */
        if (!Boolean.TRUE.equals(
                kra.getProjectDepartment()
                        .getProject()
                        .getActive())) {

            throw new IllegalStateException(
                    "Cannot activate KRA because project is inactive");
        }

        kra.setActive(true);

        projectKraRepository.save(kra);
    }


    @Override
    public void deactivateKra(Long kraId) {

        ProjectKraEntity kra =
                projectKraRepository.findById(kraId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project KRA not found with id: "
                                                + kraId));

        Long departmentId =
                kra.getProjectDepartment()
                        .getDepartment()
                        .getId();

        accessScopeService.validateDepartmentAccess(departmentId);

        if (!Boolean.TRUE.equals(kra.getActive())) {
            throw new IllegalStateException(
                    "Project KRA is already inactive");
        }

        kra.setActive(false);

        projectKraRepository.save(kra);
    }


    /**
     * Resolves the project department requested by an update.
     *
     * ADMIN / HR_ADMIN may change project and department. If the
     * department is not assigned to the project yet, it is assigned.
     * MANAGER may change only the project, and only to one
     * assigned to the KRA's current department.
     */
    private ProjectDepartmentEntity resolveTargetProjectDepartment(
            ProjectKraEntity kra,
            ProjectKraUpdateRequest request) {

        ProjectDepartmentEntity current =
                kra.getProjectDepartment();

        Long currentProjectId = current.getProject().getId();
        Long currentDepartmentId = current.getDepartment().getId();

        Long projectId =
                request.projectId() != null
                        ? request.projectId()
                        : currentProjectId;

        Long departmentId =
                request.departmentId() != null
                        ? request.departmentId()
                        : currentDepartmentId;

        if (projectId.equals(currentProjectId)
                && departmentId.equals(currentDepartmentId)) {
            return current;
        }

        UserEntity currentUser =
                customUserService.getCurrentUser();

        boolean admin =
                accessScopeService.isAdmin(currentUser)
                        || accessScopeService.isHrAdmin(currentUser);

        if (!admin && !departmentId.equals(currentDepartmentId)) {
            throw new AccessDeniedException(
                    "You do not have permission to change the department of a KRA");
        }

        /*
         * Reuses the normal assignment rules: project and department
         * must exist and be active.
         */
        if (admin && !projectDepartmentRepository
                .existsByProjectIdAndDepartmentId(projectId, departmentId)) {

            projectDepartmentService.assignDepartmentToProject(
                    new ProjectDepartmentCreateRequest(projectId, departmentId));
        }

        return projectDepartmentRepository
                .findByProjectIdAndDepartmentId(projectId, departmentId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Project " + projectId
                                        + " is not assigned to department "
                                        + departmentId));
    }


    /**
     * Validates access to a single KRA.
     */
    private void validateReadAccess(ProjectKraEntity kra) {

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

            Long departmentId =
                    kra.getProjectDepartment()
                            .getDepartment()
                            .getId();

            accessScopeService
                    .validateDepartmentAccess(departmentId);

            return;
        }


        /*
         * EMPLOYEE
         *
         * Same scope as the employee list API.
         */
        if (currentUser.getEmployee() != null) {

            Specification<ProjectKraEntity> employeeAccess =
                    employeeScope(currentUser)
                            .and((root, query, criteriaBuilder) ->
                                    criteriaBuilder.equal(
                                            root.get("id"),
                                            kra.getId()
                                    ));

            boolean hasAccess =
                    projectKraRepository.exists(employeeAccess);

            if (hasAccess) {
                return;
            }
        }


        throw new AccessDeniedException(
                "You do not have permission to access this project KRA");
    }


    /**
     * KRAs an employee may see: every KRA of their own department(s),
     * plus any KRA where they have an ACTIVE KPA assignment.
     */
    private Specification<ProjectKraEntity> employeeScope(
            UserEntity currentUser) {

        Specification<ProjectKraEntity> assigned =
                ProjectKraSpecification
                        .hasEmployeeAssignment(
                                currentUser.getEmployee().getId());

        Set<Long> departmentIds =
                getAuthorizedDepartmentIds(currentUser);

        if (departmentIds.isEmpty()) {
            return assigned;
        }

        return ProjectKraSpecification
                .hasDepartmentIds(departmentIds)
                .or(assigned);
    }


    /**
     * Gets all departments the user belongs to.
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

    @Override
    public void deleteKra(Long kraId) {

        ProjectKraEntity kra = projectKraRepository.findById(kraId)
                .orElseThrow(() -> new IllegalArgumentException("Project KRA not found with id: " + kraId));

        DeletionGuard.requireUnused("KRA", Map.of("KPAs", projectKraRepository.countKpas(kraId)));

        projectKraRepository.delete(kra);
        projectKraRepository.flush();
    }
}
