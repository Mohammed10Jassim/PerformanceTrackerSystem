package com.pt.PerformanceTracker.performance.kpaEmployee.serviceImpl;

import java.util.Map;
import com.pt.PerformanceTracker.common.util.DeletionGuard;
import com.pt.PerformanceTracker.performance.kpaEmployee.dto.ProjectKpaEmployeeUpdateRequest;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.organization.employee.repository.EmployeeRepository;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.performance.kpa.entity.ProjectKpaEntity;
import com.pt.PerformanceTracker.performance.kpa.repository.ProjectKpaRepository;
import com.pt.PerformanceTracker.performance.kpaEmployee.dto.ProjectKpaEmployeeCreateRequest;
import com.pt.PerformanceTracker.performance.kpaEmployee.dto.ProjectKpaEmployeeResponse;
import com.pt.PerformanceTracker.performance.kpaEmployee.entity.ProjectKpaEmployeeEntity;
import com.pt.PerformanceTracker.performance.kpaEmployee.mapper.ProjectKpaEmployeeMapper;
import com.pt.PerformanceTracker.performance.kpaEmployee.repository.ProjectKpaEmployeeRepository;
import com.pt.PerformanceTracker.performance.kpaEmployee.service.ProjectKpaEmployeeService;
import com.pt.PerformanceTracker.performance.kpaEmployee.specification.ProjectKpaEmployeeSpecification;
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
public class ProjectKpaEmployeeServiceImpl
        implements ProjectKpaEmployeeService {

    private final ProjectKpaEmployeeRepository projectKpaEmployeeRepository;

    private final ProjectKpaRepository projectKpaRepository;

    private final EmployeeRepository employeeRepository;

    private final ProjectKpaEmployeeMapper projectKpaEmployeeMapper;

    private final AccessScopeService accessScopeService;

    private final CustomUserService customUserService;


    @Override
    public ProjectKpaEmployeeResponse assignEmployee(
            ProjectKpaEmployeeCreateRequest request) {

        ProjectKpaEntity projectKpa = getAssignableKpa(request.projectKpaId());

        EmployeeEntity employee = getAssignableEmployee(request.employeeId(), departmentIdOf(projectKpa));

        ProjectKpaEmployeeEntity existingAssignment =
                projectKpaEmployeeRepository
                        .findByProjectKpaIdAndEmployeeId(
                                request.projectKpaId(),
                                request.employeeId())
                        .orElse(null);

        if (existingAssignment != null) {

            if (Boolean.TRUE.equals(existingAssignment.getActive())) {
                throw new IllegalArgumentException(
                        "Employee is already assigned to this Project KPA");
            }

            existingAssignment.setActive(true);

            return projectKpaEmployeeMapper.toResponse(
                    existingAssignment);
        }

        ProjectKpaEmployeeEntity assignment =
                projectKpaEmployeeMapper.toEntity(request);

        assignment.setProjectKpa(projectKpa);
        assignment.setEmployee(employee);

        ProjectKpaEmployeeEntity savedAssignment =
                projectKpaEmployeeRepository.save(assignment);

        return projectKpaEmployeeMapper.toResponse(
                savedAssignment);
    }


    @Override
    @Transactional(readOnly = true)
    public ProjectKpaEmployeeResponse getById(Long id) {

        ProjectKpaEmployeeEntity assignment =
                projectKpaEmployeeRepository.findById(id)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project KPA Employee assignment not found with id: "
                                                + id));

        validateReadAccess(assignment);

        return projectKpaEmployeeMapper.toResponse(
                assignment);
    }


    @Override
    @Transactional(readOnly = true)
    public Page<ProjectKpaEmployeeResponse> getAssignments(
            Long projectKpaId,
            Long employeeId,
            Long projectId,
            Long departmentId,
            boolean activeOnly,
            Pageable pageable) {

        UserEntity currentUser =
                customUserService.getCurrentUser();

        /*
         * ADMIN / HR_ADMIN
         *
         * Can view all assignments.
         */
        if (accessScopeService.isAdmin(currentUser)
                || accessScopeService.isHrAdmin(currentUser)) {

            Specification<ProjectKpaEmployeeEntity> specification =
                    Specification.allOf(
                            ProjectKpaEmployeeSpecification.hasProjectKpaId(projectKpaId),
                            ProjectKpaEmployeeSpecification.hasEmployeeId(employeeId),
                            ProjectKpaEmployeeSpecification.hasProjectId(projectId),
                            ProjectKpaEmployeeSpecification.hasDepartmentId(departmentId),
                            ProjectKpaEmployeeSpecification.isActive(activeOnly)
                    );

            return projectKpaEmployeeRepository
                    .findAll(specification, pageable)
                    .map(projectKpaEmployeeMapper::toResponse);
        }


        /*
         * MANAGER
         *
         * Can view assignments only for
         * departments within their scope.
         */
        if (accessScopeService.hasManagementRole(currentUser)) {

            Specification<ProjectKpaEmployeeEntity> specification =
                    Specification.allOf(
                            ProjectKpaEmployeeSpecification.hasProjectKpaId(projectKpaId),
                            ProjectKpaEmployeeSpecification.hasEmployeeId(employeeId),
                            ProjectKpaEmployeeSpecification.hasProjectId(projectId),
                            ProjectKpaEmployeeSpecification.hasDepartmentId(departmentId),
                            ProjectKpaEmployeeSpecification.isActive(activeOnly)
                    );

            if (departmentId != null) {

                accessScopeService.validateDepartmentAccess(
                        departmentId);

            } else {

                Set<Long> authorizedDepartmentIds =
                        getAuthorizedDepartmentIds(currentUser);

                if (authorizedDepartmentIds.isEmpty()) {
                    return Page.empty(pageable);
                }

                specification =
                        specification.and(
                                ProjectKpaEmployeeSpecification
                                        .hasDepartmentIds(
                                                authorizedDepartmentIds));
            }

            return projectKpaEmployeeRepository
                    .findAll(specification, pageable)
                    .map(projectKpaEmployeeMapper::toResponse);
        }


        /*
         * EMPLOYEE
         *
         * Ignore employeeId supplied by the client.
         *
         * Force the query to the currently
         * authenticated employee.
         */
        if (currentUser.getEmployee() == null) {
            return Page.empty(pageable);
        }

        Long currentEmployeeId =
                currentUser.getEmployee().getId();

        Specification<ProjectKpaEmployeeEntity> specification =
                Specification.allOf(
                        ProjectKpaEmployeeSpecification
                                .hasProjectKpaId(projectKpaId),

                        ProjectKpaEmployeeSpecification
                                .hasProjectId(projectId),

                        ProjectKpaEmployeeSpecification
                                .hasDepartmentId(departmentId),

                        ProjectKpaEmployeeSpecification
                                .hasEmployeeId(currentEmployeeId),

                        ProjectKpaEmployeeSpecification
                                .isActive(activeOnly)
                );

        return projectKpaEmployeeRepository
                .findAll(specification, pageable)
                .map(projectKpaEmployeeMapper::toResponse);
    }


    @Override
    public void activate(Long id) {

        ProjectKpaEmployeeEntity assignment =
                projectKpaEmployeeRepository.findById(id)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project KPA Employee assignment not found with id: "
                                                + id));

        Long departmentId =
                assignment.getProjectKpa()
                        .getProjectKra()
                        .getProjectDepartment()
                        .getDepartment()
                        .getId();

        accessScopeService.validateDepartmentAccess(
                departmentId);

        if (Boolean.TRUE.equals(assignment.getActive())) {
            throw new IllegalArgumentException(
                    "Project KPA Employee assignment is already active");
        }

        if (!Boolean.TRUE.equals(
                assignment.getProjectKpa().getActive())) {

            throw new IllegalArgumentException(
                    "Cannot activate assignment because Project KPA is inactive");
        }

        if (!Boolean.TRUE.equals(
                assignment.getEmployee().getActive())) {

            throw new IllegalArgumentException(
                    "Cannot activate assignment because Employee is inactive");
        }

        assignment.setActive(true);
    }


    @Override
    public void deactivate(Long id) {

        ProjectKpaEmployeeEntity assignment =
                projectKpaEmployeeRepository.findById(id)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project KPA Employee assignment not found with id: "
                                                + id));

        Long departmentId =
                assignment.getProjectKpa()
                        .getProjectKra()
                        .getProjectDepartment()
                        .getDepartment()
                        .getId();

        accessScopeService.validateDepartmentAccess(
                departmentId);

        if (!Boolean.TRUE.equals(
                assignment.getActive())) {

            throw new IllegalArgumentException(
                    "Project KPA Employee assignment is already inactive");
        }

        assignment.setActive(false);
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


    private void validateReadAccess(
            ProjectKpaEmployeeEntity assignment) {

        UserEntity currentUser =
                customUserService.getCurrentUser();

        /*
         * ADMIN / HR_ADMIN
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
                    assignment.getProjectKpa()
                            .getProjectKra()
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
         * Employee can only view their own assignment.
         */
        if (currentUser.getEmployee() != null
                && assignment.getEmployee() != null
                && assignment.getEmployee()
                .getId()
                .equals(currentUser.getEmployee().getId())) {

            return;
        }

        throw new AccessDeniedException(
                "You do not have permission to view this assignment");
    }

    /* Tasks belong to the employee who did them, so only an assignment without tasks can change. */
    @Override
    public ProjectKpaEmployeeResponse update(Long id, ProjectKpaEmployeeUpdateRequest request) {

        ProjectKpaEmployeeEntity assignment = getAssignment(id);

        accessScopeService.validateDepartmentAccess(departmentIdOf(assignment.getProjectKpa()));

        Long projectKpaId = request.projectKpaId() != null ? request.projectKpaId() : assignment.getProjectKpa().getId();
        Long employeeId = request.employeeId() != null ? request.employeeId() : assignment.getEmployee().getId();

        if (projectKpaId.equals(assignment.getProjectKpa().getId()) && employeeId.equals(assignment.getEmployee().getId())) {
            return projectKpaEmployeeMapper.toResponse(assignment);
        }

        DeletionGuard.requireUnused("KPA assignment", "changed", Map.of("tasks", projectKpaEmployeeRepository.countTasks(id)));

        // Same rules as a new assignment, including the manager's department.
        ProjectKpaEntity projectKpa = getAssignableKpa(projectKpaId);
        EmployeeEntity employee = getAssignableEmployee(employeeId, departmentIdOf(projectKpa));

        if (projectKpaEmployeeRepository.existsByProjectKpaIdAndEmployeeId(projectKpaId, employeeId)) {
            throw new IllegalArgumentException("Employee is already assigned to this Project KPA");
        }

        assignment.setProjectKpa(projectKpa);
        assignment.setEmployee(employee);

        return projectKpaEmployeeMapper.toResponse(projectKpaEmployeeRepository.saveAndFlush(assignment));
    }


    @Override
    public void delete(Long id) {

        ProjectKpaEmployeeEntity assignment = getAssignment(id);

        DeletionGuard.requireUnused("KPA assignment", Map.of("tasks", projectKpaEmployeeRepository.countTasks(id)));

        projectKpaEmployeeRepository.delete(assignment);
        projectKpaEmployeeRepository.flush();
    }


    private ProjectKpaEmployeeEntity getAssignment(Long id) {

        return projectKpaEmployeeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Project KPA Employee assignment not found with id: " + id));
    }


    private Long departmentIdOf(ProjectKpaEntity projectKpa) {

        return projectKpa.getProjectKra().getProjectDepartment().getDepartment().getId();
    }


    private ProjectKpaEntity getAssignableKpa(Long projectKpaId) {

        ProjectKpaEntity projectKpa =
                projectKpaRepository.findById(projectKpaId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project KPA not found with id: "
                                                + projectKpaId));

        Long departmentId =
                projectKpa.getProjectKra()
                        .getProjectDepartment()
                        .getDepartment()
                        .getId();

        accessScopeService.validateDepartmentAccess(departmentId);

        if (!Boolean.TRUE.equals(projectKpa.getActive())) {
            throw new IllegalArgumentException(
                    "Cannot assign employee to an inactive Project KPA");
        }

        return projectKpa;
    }


    private EmployeeEntity getAssignableEmployee(Long employeeId, Long departmentId) {

        EmployeeEntity employee =
                employeeRepository.findById(employeeId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Employee not found with id: "
                                                + employeeId));

        if (!Boolean.TRUE.equals(employee.getActive())) {
            throw new IllegalArgumentException(
                    "Cannot assign an inactive employee to a Project KPA");
        }

        boolean belongsToDepartment =
                employee.getDepartmentDesignations()
                        .stream()
                        .anyMatch(departmentDesignation ->
                                departmentDesignation
                                        .getDepartment()
                                        .getId()
                                        .equals(departmentId));

        if (!belongsToDepartment) {
            throw new IllegalArgumentException(
                    "Employee does not belong to the department of this Project KPA");
        }

        return employee;
    }
}
