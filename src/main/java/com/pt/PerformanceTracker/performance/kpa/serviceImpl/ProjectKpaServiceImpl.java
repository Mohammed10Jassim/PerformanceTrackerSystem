package com.pt.PerformanceTracker.performance.kpa.serviceImpl;

import com.pt.PerformanceTracker.common.exception.ResourceInUseException;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.performance.kpa.dto.ProjectKpaCreateRequest;
import com.pt.PerformanceTracker.performance.kpa.dto.ProjectKpaResponse;
import com.pt.PerformanceTracker.performance.kpa.dto.ProjectKpaUpdateRequest;
import com.pt.PerformanceTracker.performance.kpa.entity.ProjectKpaEntity;
import com.pt.PerformanceTracker.performance.kpa.mapper.ProjectKpaMapper;
import com.pt.PerformanceTracker.performance.kpa.repository.ProjectKpaRepository;
import com.pt.PerformanceTracker.performance.kpa.service.ProjectKpaService;
import com.pt.PerformanceTracker.performance.kpa.specification.ProjectKpaSpecification;
import com.pt.PerformanceTracker.performance.kra.entity.ProjectKraEntity;
import com.pt.PerformanceTracker.performance.kra.repository.ProjectKraRepository;
import com.pt.PerformanceTracker.performance.kpaEmployee.repository.ProjectKpaEmployeeRepository;
import com.pt.PerformanceTracker.security.access.AccessScopeService;
import com.pt.PerformanceTracker.security.service.CustomUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectKpaServiceImpl implements ProjectKpaService {

    private final ProjectKpaRepository projectKpaRepository;

    private final ProjectKraRepository projectKraRepository;

    private final ProjectKpaMapper projectKpaMapper;

    private final AccessScopeService accessScopeService;

    private final CustomUserService customUserService;

    private final ProjectKpaEmployeeRepository projectKpaEmployeeRepository;


    @Override
    public ProjectKpaResponse createProjectKpa(
            ProjectKpaCreateRequest request) {

        ProjectKraEntity projectKra =
                projectKraRepository.findById(request.projectKraId())
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project KRA not found with id: "
                                                + request.projectKraId()));

        Long departmentId =
                projectKra.getProjectDepartment()
                        .getDepartment()
                        .getId();

        accessScopeService.validateDepartmentAccess(
                departmentId);


        if (!Boolean.TRUE.equals(projectKra.getActive())) {
            throw new IllegalArgumentException(
                    "Cannot create KPA for an inactive Project KRA");
        }

        String kpaName =
                request.kpaName().trim();

        if (projectKpaRepository
                .existsByProjectKraIdAndKpaNameIgnoreCase(
                        request.projectKraId(),
                        kpaName)) {

            throw new IllegalArgumentException(
                    "Project KPA already exists with name: "
                            + kpaName);
        }


        ProjectKpaEntity projectKpa =
                projectKpaMapper.toEntity(request);

        projectKpa.setProjectKra(projectKra);
        projectKpa.setKpaName(kpaName);

        ProjectKpaEntity savedProjectKpa =
                projectKpaRepository.save(projectKpa);

        return projectKpaMapper.toResponse(
                savedProjectKpa);
    }


    @Override
    @Transactional(readOnly = true)
    public ProjectKpaResponse getProjectKpaById(
            Long projectKpaId) {

        ProjectKpaEntity projectKpa =
                getProjectKpaEntity(projectKpaId);

        validateReadAccess(projectKpa);

        return projectKpaMapper.toResponse(
                projectKpa);
    }


    @Override
    @Transactional(readOnly = true)
    public Page<ProjectKpaResponse> getProjectKpas(
            Long projectKraId,
            Long projectId,
            Long departmentId,
            Long employeeId,
            String search,
            boolean activeOnly,
            Pageable pageable) {

        UserEntity currentUser =
                customUserService.getCurrentUser();


        Specification<ProjectKpaEntity> specification =
                Specification.where(
                                ProjectKpaSpecification
                                        .hasProjectKraId(projectKraId))
                        .and(
                                ProjectKpaSpecification
                                        .hasProjectId(projectId))
                        .and(
                                ProjectKpaSpecification
                                        .hasDepartmentId(departmentId))
                        .and(
                                ProjectKpaSpecification
                                        .search(search))
                        .and(
                                ProjectKpaSpecification
                                        .isActive(activeOnly));


        /*
         * ADMIN and HR_ADMIN
         *
         * Can view all KPAs.
         */
        if (accessScopeService.isAdmin(currentUser)
                || accessScopeService.isHrAdmin(currentUser)) {

            specification =
                    specification.and(
                            ProjectKpaSpecification
                                    .hasEmployeeAssignment(employeeId));

            return projectKpaRepository
                    .findAll(specification, pageable)
                    .map(projectKpaMapper::toResponse);
        }


        /*
         * MANAGER
         *
         * Can view KPAs only from departments
         * within their authorized scope.
         */
        if (accessScopeService.hasManagementRole(currentUser)) {

            if (departmentId != null) {

                /*
                 * If the client supplied a department,
                 * verify that the manager is authorized
                 * for it.
                 */
                accessScopeService.validateDepartmentAccess(
                        departmentId);

            } else {

                /*
                 * No department filter was supplied.
                 *
                 * Restrict internally to all departments
                 * accessible to the manager.
                 */
                Set<Long> authorizedDepartmentIds =
                        getAuthorizedDepartmentIds(currentUser);

                if (authorizedDepartmentIds.isEmpty()) {
                    return Page.empty(pageable);
                }

                specification =
                        specification.and(
                                ProjectKpaSpecification
                                        .hasDepartmentIds(
                                                authorizedDepartmentIds));
            }

            specification =
                    specification.and(
                            ProjectKpaSpecification
                                    .hasEmployeeAssignment(employeeId));

            return projectKpaRepository
                    .findAll(specification, pageable)
                    .map(projectKpaMapper::toResponse);
        }


        /*
         * EMPLOYEE
         *
         * Ignore department/project/KRA/employee scope supplied
         * by the client as an authorization mechanism.
         *
         * Restrict the result to KPAs where the current
         * employee has an ACTIVE assignment.
         */
        if (currentUser.getEmployee() == null) {
            return Page.empty(pageable);
        }

        Long currentEmployeeId =
                currentUser.getEmployee().getId();

        specification =
                specification.and(
                        ProjectKpaSpecification
                                .hasEmployeeAssignment(
                                        currentEmployeeId));

        return projectKpaRepository
                .findAll(specification, pageable)
                .map(projectKpaMapper::toResponse);
    }


    @Override
    public ProjectKpaResponse updateProjectKpa(
            Long projectKpaId,
            ProjectKpaUpdateRequest request) {

        ProjectKpaEntity projectKpa =
                getProjectKpaEntity(projectKpaId);

        Long departmentId =
                projectKpa.getProjectKra()
                        .getProjectDepartment()
                        .getDepartment()
                        .getId();

        accessScopeService.validateDepartmentAccess(
                departmentId);


        if (request.kpaName() != null
                && !request.kpaName().isBlank()) {

            String kpaName =
                    request.kpaName().trim();

            boolean nameChanged =
                    !projectKpa.getKpaName()
                            .equalsIgnoreCase(kpaName);

            if (nameChanged
                    && projectKpaRepository
                    .existsByProjectKraIdAndKpaNameIgnoreCase(
                            projectKpa.getProjectKra().getId(),
                            kpaName)) {

                throw new IllegalArgumentException(
                        "Project KPA already exists with name: "
                                + kpaName);
            }
        }


        projectKpaMapper.updateEntity(
                request,
                projectKpa);


        if (request.kpaName() != null
                && !request.kpaName().isBlank()) {

            projectKpa.setKpaName(
                    request.kpaName().trim());
        }

        return projectKpaMapper.toResponse(
                projectKpa);
    }


    @Override
    public void activateProjectKpa(
            Long projectKpaId) {

        ProjectKpaEntity projectKpa =
                getProjectKpaEntity(projectKpaId);

        Long departmentId =
                projectKpa.getProjectKra()
                        .getProjectDepartment()
                        .getDepartment()
                        .getId();

        accessScopeService.validateDepartmentAccess(
                departmentId);


        if (Boolean.TRUE.equals(projectKpa.getActive())) {
            throw new IllegalArgumentException(
                    "Project KPA is already active");
        }


        if (!Boolean.TRUE.equals(
                projectKpa.getProjectKra().getActive())) {

            throw new IllegalArgumentException(
                    "Cannot activate KPA because the Project KRA is inactive");
        }

        projectKpa.setActive(true);
    }


    @Override
    public void deactivateProjectKpa(
            Long projectKpaId) {

        ProjectKpaEntity projectKpa =
                getProjectKpaEntity(projectKpaId);

        Long departmentId =
                projectKpa.getProjectKra()
                        .getProjectDepartment()
                        .getDepartment()
                        .getId();

        accessScopeService.validateDepartmentAccess(
                departmentId);


        if (!Boolean.TRUE.equals(projectKpa.getActive())) {
            throw new IllegalArgumentException(
                    "Project KPA is already inactive");
        }

        projectKpa.setActive(false);
    }


    private void validateReadAccess(
            ProjectKpaEntity projectKpa) {

        UserEntity currentUser =
                customUserService.getCurrentUser();


        /*
         * ADMIN and HR_ADMIN
         */
        if (accessScopeService.isAdmin(currentUser)
                || accessScopeService.isHrAdmin(currentUser)) {
            return;
        }


        /*
         * MANAGER
         */
        if (accessScopeService.hasManagementRole(currentUser)) {

            Long departmentId =
                    projectKpa.getProjectKra()
                            .getProjectDepartment()
                            .getDepartment()
                            .getId();

            accessScopeService.validateDepartmentAccess(
                    departmentId);

            return;
        }


        /*
         * EMPLOYEE
         *
         * Employee can view the KPA only when there
         * is an active assignment to that KPA.
         */
        if (currentUser.getEmployee() == null) {
            throw new AccessDeniedException(
                    "You do not have permission to access this KPA");
        }

        Long currentEmployeeId =
                currentUser.getEmployee().getId();

        boolean assigned =
                projectKpaEmployeeRepository
                        .findByProjectKpaIdAndEmployeeIdAndActiveTrue(
                                projectKpa.getId(),
                                currentEmployeeId)
                        .isPresent();

        if (assigned) {
            return;
        }

        throw new AccessDeniedException(
                "You do not have permission to access this KPA");
    }


    private Set<Long> getAuthorizedDepartmentIds(UserEntity currentUser) {

        if (currentUser.getEmployee() == null
                || currentUser.getEmployee().getDepartmentDesignations() == null) {
            return Set.of();
        }

        return currentUser.getEmployee()
                .getDepartmentDesignations()
                .stream()
                .filter(dd -> dd.getDepartment() != null)
                .map(dd -> dd.getDepartment().getId())
                .collect(Collectors.toSet());
    }


    private ProjectKpaEntity getProjectKpaEntity(
            Long projectKpaId) {

        return projectKpaRepository.findById(projectKpaId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Project KPA not found with id: "
                                        + projectKpaId));
    }

    /* Unassigning only deactivates the assignment, so the leftover rows go with the KPA. Tasks are work history and block it. */
    @Override
    public void deleteProjectKpa(Long projectKpaId) {

        ProjectKpaEntity projectKpa = getProjectKpaEntity(projectKpaId);

        long assigned = projectKpaRepository.countActiveAssignments(projectKpaId);
        long tasks = projectKpaRepository.countTasks(projectKpaId);

        if (assigned > 0 || tasks > 0) {
            throw new ResourceInUseException("KPA cannot be deleted because it is still in use (assigned employees: "
                    + assigned + ", tasks: " + tasks + "). Unassign the employees and delete the tasks first; "
                    + "inactive tasks count too. To keep the tasks, deactivate the KPA instead.");
        }

        projectKpaRepository.deleteInactiveAssignments(projectKpaId);
        projectKpaRepository.delete(projectKpa);
        projectKpaRepository.flush();
    }
}
