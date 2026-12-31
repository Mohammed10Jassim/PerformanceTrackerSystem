package com.pt.PerformanceTracker.performance.kpaTask.serviceImpl;

import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.performance.kpaEmployee.entity.ProjectKpaEmployeeEntity;
import com.pt.PerformanceTracker.performance.kpaEmployee.repository.ProjectKpaEmployeeRepository;
import com.pt.PerformanceTracker.performance.kpaTask.dto.ProjectKpaTaskCreateRequest;
import com.pt.PerformanceTracker.performance.kpaTask.dto.ProjectKpaTaskResponse;
import com.pt.PerformanceTracker.performance.kpaTask.dto.ProjectKpaTaskUpdateRequest;
import com.pt.PerformanceTracker.performance.kpaTask.entity.ProjectKpaTaskEntity;
import com.pt.PerformanceTracker.performance.kpaTask.entity.TaskStatus;
import com.pt.PerformanceTracker.performance.kpaTask.repository.ProjectKpaTaskRepository;
import com.pt.PerformanceTracker.performance.kpaTask.service.ProjectKpaTaskService;
import com.pt.PerformanceTracker.performance.kpaTask.specification.ProjectKpaTaskSpecification;
import com.pt.PerformanceTracker.security.access.AccessScopeService;
import com.pt.PerformanceTracker.security.service.CustomUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectKpaTaskServiceImpl
        implements ProjectKpaTaskService {

    private final ProjectKpaTaskRepository projectKpaTaskRepository;

    private final ProjectKpaEmployeeRepository projectKpaEmployeeRepository;

    private final CustomUserService customUserService;

    private final AccessScopeService accessScopeService;


    @Override
    public ProjectKpaTaskResponse createTask(
            ProjectKpaTaskCreateRequest request) {

        UserEntity currentUser =
                customUserService.getCurrentUser();

        ProjectKpaEmployeeEntity assignment =
                projectKpaEmployeeRepository
                        .findById(
                                request.kpaEmployeeAssignmentId())
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "KPA assignment not found with id: "
                                                + request.kpaEmployeeAssignmentId()));

        /*
         * Verify that the current user is allowed
         * to create a task for this assignment.
         */
        validateAssignmentAccess(
                assignment,
                currentUser
        );

        /*
         * Task can only be created against
         * an active assignment.
         */
        if (!Boolean.TRUE.equals(
                assignment.getActive())) {

            throw new IllegalArgumentException(
                    "Cannot create task because the KPA assignment is inactive");
        }

        /*
         * Task can only be created when
         * the parent KPA is active.
         */
        if (!Boolean.TRUE.equals(
                assignment.getProjectKpa().getActive())) {

            throw new IllegalArgumentException(
                    "Cannot create task because the Project KPA is inactive");
        }

        String taskName =
                request.taskName().trim();

        ProjectKpaTaskEntity existingTask =
                projectKpaTaskRepository
                        .findByKpaEmployeeAssignmentIdAndTaskNameIgnoreCase(
                                assignment.getId(),
                                taskName
                        )
                        .orElse(null);

        /*
         * Existing inactive task:
         * reactivate instead of creating duplicate.
         */
        if (existingTask != null) {

            if (Boolean.TRUE.equals(
                    existingTask.getActive())) {

                throw new IllegalArgumentException(
                        "Task already exists with name: "
                                + taskName);
            }

            /*
             * Reactivating a task is reserved for ADMIN / HR_ADMIN / MANAGER,
             * so an employee cannot bring back a deactivated task by
             * creating it again under the same name.
             */
            if (!isElevated(currentUser)) {

                throw new IllegalArgumentException(
                        "A deactivated task already exists with name: "
                                + taskName
                                + ". Use a different name or ask your manager to reactivate it");
            }

            existingTask.setActive(true);

            existingTask.setDescription(
                    request.description());

            existingTask.setStatus(
                    TaskStatus.PENDING);

            recalculateCompletionPercentage(
                    assignment);

            return toResponse(existingTask);
        }

        ProjectKpaTaskEntity task =
                ProjectKpaTaskEntity.builder()
                        .kpaEmployeeAssignment(assignment)
                        .taskName(taskName)
                        .description(request.description())
                        .status(TaskStatus.PENDING)
                        .build();

        ProjectKpaTaskEntity savedTask =
                projectKpaTaskRepository.save(task);

        /*
         * Recalculate KPA completion after
         * creating the task.
         */
        recalculateCompletionPercentage(
                assignment);

        return toResponse(savedTask);
    }


    @Override
    @Transactional(readOnly = true)
    public ProjectKpaTaskResponse getTaskById(
            Long taskId) {

        ProjectKpaTaskEntity task =
                projectKpaTaskRepository.findById(taskId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Task not found with id: "
                                                + taskId));

        UserEntity currentUser =
                customUserService.getCurrentUser();

        if (!canViewTask(task, currentUser)) {

            throw new AccessDeniedException(
                    "You do not have permission to view this task");
        }

        return toResponse(task);
    }


    @Override
    @Transactional(readOnly = true)
    public Page<ProjectKpaTaskResponse> getTasks(
            Long assignmentId,
            Long employeeId,
            Long projectId,
            Long departmentId,
            TaskStatus status,
            String search,
            boolean activeOnly,
            Pageable pageable) {

        UserEntity currentUser =
                customUserService.getCurrentUser();


        /*
         * ADMIN / HR_ADMIN
         *
         * No additional scope restriction.
         */
        if (accessScopeService.isAdmin(currentUser)
                || accessScopeService.isHrAdmin(currentUser)) {

            Specification<ProjectKpaTaskEntity> specification =
                    Specification.allOf(

                            ProjectKpaTaskSpecification
                                    .hasAssignmentId(
                                            assignmentId),

                            ProjectKpaTaskSpecification
                                    .hasEmployeeId(
                                            employeeId),

                            ProjectKpaTaskSpecification
                                    .hasProjectId(
                                            projectId),

                            ProjectKpaTaskSpecification
                                    .hasDepartmentId(
                                            departmentId),

                            ProjectKpaTaskSpecification
                                    .hasStatus(status),

                            ProjectKpaTaskSpecification
                                    .search(search),

                            ProjectKpaTaskSpecification
                                    .isActive(activeOnly)
                    );

            return projectKpaTaskRepository
                    .findAll(specification, pageable)
                    .map(this::toResponse);
        }


        /*
         * MANAGER
         */
        if (accessScopeService.hasManagementRole(
                currentUser)) {

            Specification<ProjectKpaTaskEntity> specification =
                    Specification.allOf(

                            ProjectKpaTaskSpecification
                                    .hasAssignmentId(
                                            assignmentId),

                            ProjectKpaTaskSpecification
                                    .hasEmployeeId(
                                            employeeId),

                            ProjectKpaTaskSpecification
                                    .hasProjectId(
                                            projectId),

                            ProjectKpaTaskSpecification
                                    .hasDepartmentId(
                                            departmentId),

                            ProjectKpaTaskSpecification
                                    .hasStatus(status),

                            ProjectKpaTaskSpecification
                                    .search(search),

                            ProjectKpaTaskSpecification
                                    .isActive(activeOnly)
                    );

            /*
             * If departmentId was supplied,
             * verify manager access to it.
             */
            if (departmentId != null) {

                accessScopeService
                        .validateDepartmentAccess(
                                departmentId);

            } else {

                /*
                 * No department filter supplied.
                 *
                 * Internally restrict results to
                 * the manager's authorized departments.
                 */
                Set<Long> departmentIds =
                        getAuthorizedDepartmentIds(
                                currentUser);

                if (departmentIds.isEmpty()) {
                    return Page.empty(pageable);
                }

                specification =
                        specification.and(
                                ProjectKpaTaskSpecification
                                        .hasDepartmentIds(
                                                departmentIds));
            }

            return projectKpaTaskRepository
                    .findAll(specification, pageable)
                    .map(this::toResponse);
        }


        /*
         * EMPLOYEE
         *
         * Ignore employeeId supplied by the caller.
         *
         * Always use the employee ID from the
         * authenticated user.
         *
         * Only tasks belonging to an active
         * KPA assignment are visible.
         */
        if (currentUser.getEmployee() != null) {

            Long currentEmployeeId =
                    currentUser.getEmployee().getId();

            Specification<ProjectKpaTaskEntity> specification =
                    Specification.allOf(

                            ProjectKpaTaskSpecification
                                    .hasAssignmentId(
                                            assignmentId),

                            ProjectKpaTaskSpecification
                                    .hasProjectId(
                                            projectId),

                            ProjectKpaTaskSpecification
                                    .hasDepartmentId(
                                            departmentId),

                            ProjectKpaTaskSpecification
                                    .hasStatus(status),

                            ProjectKpaTaskSpecification
                                    .search(search),

                            ProjectKpaTaskSpecification
                                    .isActive(activeOnly),

                            ProjectKpaTaskSpecification
                                    .hasEmployeeId(
                                            currentEmployeeId),

                            ProjectKpaTaskSpecification
                                    .isAssignmentActive()
                    );

            return projectKpaTaskRepository
                    .findAll(specification, pageable)
                    .map(this::toResponse);
        }


        return Page.empty(pageable);
    }


    @Override
    public ProjectKpaTaskResponse updateTask(
            Long taskId,
            ProjectKpaTaskUpdateRequest request) {

        ProjectKpaTaskEntity task =
                projectKpaTaskRepository.findById(taskId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Task not found with id: "
                                                + taskId));

        UserEntity currentUser =
                customUserService.getCurrentUser();

        ProjectKpaEmployeeEntity assignment =
                task.getKpaEmployeeAssignment();


        /*
         * Verify ADMIN / HR_ADMIN / MANAGER / EMPLOYEE
         * access to the task.
         */
        validateAssignmentAccess(
                assignment,
                currentUser
        );


        /*
         * Assignment must be active for normal updates.
         */
        if (!Boolean.TRUE.equals(
                assignment.getActive())) {

            throw new IllegalArgumentException(
                    "Cannot update task because the KPA assignment is inactive");
        }


        /*
         * Inactive tasks must be activated through
         * the dedicated activate endpoint first.
         */
        if (!Boolean.TRUE.equals(
                task.getActive())) {

            throw new IllegalArgumentException(
                    "Cannot update an inactive task. Activate the task first");
        }


        /*
         * Parent KPA must also be active.
         */
        if (!Boolean.TRUE.equals(
                assignment.getProjectKpa().getActive())) {

            throw new IllegalArgumentException(
                    "Cannot update task because the Project KPA is inactive");
        }


        /*
         * A plain EMPLOYEE (no ADMIN / HR_ADMIN / MANAGER role) may only move
         * the status of their own task. Sending the current name/description
         * back unchanged is accepted so a frontend can PATCH the whole object.
         */
        if (!isElevated(currentUser)) {

            boolean renaming =
                    request.taskName() != null
                            && !request.taskName().isBlank()
                            && !request.taskName().trim()
                            .equals(task.getTaskName());

            boolean changingDescription =
                    request.description() != null
                            && !request.description()
                            .equals(task.getDescription());

            if (renaming || changingDescription) {

                throw new AccessDeniedException(
                        "Employees can only update the status of their own tasks");
            }
        }


        if (request.taskName() != null
                && !request.taskName().isBlank()) {

            String taskName =
                    request.taskName().trim();

            if (!task.getTaskName()
                    .equalsIgnoreCase(taskName)) {

                ProjectKpaTaskEntity existingTask =
                        projectKpaTaskRepository
                                .findByKpaEmployeeAssignmentIdAndTaskNameIgnoreCase(
                                        assignment.getId(),
                                        taskName
                                )
                                .orElse(null);

                if (existingTask != null
                        && !existingTask.getId()
                        .equals(task.getId())) {

                    throw new IllegalArgumentException(
                            "Task already exists with name: "
                                    + taskName);
                }
            }

            task.setTaskName(taskName);
        }


        if (request.description() != null) {

            task.setDescription(
                    request.description());
        }


        if (request.status() != null) {

            task.setStatus(
                    request.status());
        }


        recalculateCompletionPercentage(
                assignment);

        return toResponse(task);
    }


    @Override
    public void activateTask(Long taskId) {

        ProjectKpaTaskEntity task =
                projectKpaTaskRepository.findById(taskId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Task not found with id: "
                                                + taskId));

        UserEntity currentUser =
                customUserService.getCurrentUser();

        ProjectKpaEmployeeEntity assignment =
                task.getKpaEmployeeAssignment();


        /*
         * For activation, assignment itself may be
         * inactive, so validate ownership/scope without
         * requiring active assignment.
         */
        validateAssignmentAccess(
                assignment,
                currentUser
        );


        if (Boolean.TRUE.equals(task.getActive())) {

            throw new IllegalArgumentException(
                    "Task is already active");
        }


        /*
         * Assignment must be active.
         */
        if (!Boolean.TRUE.equals(
                assignment.getActive())) {

            throw new IllegalArgumentException(
                    "Cannot activate task because the KPA assignment is inactive");
        }


        /*
         * Parent KPA must be active.
         */
        if (!Boolean.TRUE.equals(
                assignment.getProjectKpa().getActive())) {

            throw new IllegalArgumentException(
                    "Cannot activate task because the Project KPA is inactive");
        }


        task.setActive(true);

        recalculateCompletionPercentage(
                assignment);
    }


    @Override
    public void deactivateTask(Long taskId) {

        ProjectKpaTaskEntity task =
                projectKpaTaskRepository.findById(taskId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Task not found with id: "
                                                + taskId));

        UserEntity currentUser =
                customUserService.getCurrentUser();

        ProjectKpaEmployeeEntity assignment =
                task.getKpaEmployeeAssignment();


        validateAssignmentAccess(
                assignment,
                currentUser
        );


        if (!Boolean.TRUE.equals(
                task.getActive())) {

            throw new IllegalArgumentException(
                    "Task is already inactive");
        }


        task.setActive(false);

        recalculateCompletionPercentage(
                assignment);
    }


    /**
     * ADMIN / HR_ADMIN / MANAGER, as opposed to a plain EMPLOYEE.
     */
    private boolean isElevated(
            UserEntity currentUser) {

        return accessScopeService.isAdmin(currentUser)
                || accessScopeService.isHrAdmin(currentUser)
                || accessScopeService.hasManagementRole(currentUser);
    }


    /**
     * Validates whether the current user can
     * operate on a particular KPA assignment.
     *
     * ADMIN / HR_ADMIN
     *     -> all assignments
     *
     * MANAGER
     *     -> assignments belonging to their
     *        authorized departments
     *
     * EMPLOYEE
     *     -> only their own assignment
     */
    private void validateAssignmentAccess(
            ProjectKpaEmployeeEntity assignment,
            UserEntity currentUser) {

        /*
         * ADMIN / HR_ADMIN
         */
        if (accessScopeService.isAdmin(currentUser)
                || accessScopeService.isHrAdmin(currentUser)) {

            return;
        }


        Long departmentId =
                assignment
                        .getProjectKpa()
                        .getProjectKra()
                        .getProjectDepartment()
                        .getDepartment()
                        .getId();


        /*
         * MANAGER
         */
        if (accessScopeService.hasManagementRole(
                currentUser)) {

            accessScopeService
                    .validateDepartmentAccess(
                            departmentId);

            return;
        }


        /*
         * EMPLOYEE
         */
        if (currentUser.getEmployee() != null
                && assignment.getEmployee() != null
                && assignment.getEmployee()
                .getId()
                .equals(
                        currentUser
                                .getEmployee()
                                .getId())) {

            return;
        }


        throw new AccessDeniedException(
                "You do not have permission to access this KPA assignment");
    }


    /**
     * Determines whether the current user can
     * view a task.
     */
    private boolean canViewTask(
            ProjectKpaTaskEntity task,
            UserEntity currentUser) {

        ProjectKpaEmployeeEntity assignment =
                task.getKpaEmployeeAssignment();


        /*
         * ADMIN / HR_ADMIN
         */
        if (accessScopeService.isAdmin(currentUser)
                || accessScopeService.isHrAdmin(currentUser)) {

            return true;
        }


        /*
         * MANAGER
         */
        if (accessScopeService.hasManagementRole(
                currentUser)) {

            Long departmentId =
                    assignment
                            .getProjectKpa()
                            .getProjectKra()
                            .getProjectDepartment()
                            .getDepartment()
                            .getId();

            return accessScopeService
                    .canAccessDepartment(
                            currentUser,
                            departmentId);
        }


        /*
         * EMPLOYEE
         */
        return currentUser.getEmployee() != null
                && assignment.getEmployee() != null
                && assignment.getEmployee()
                .getId()
                .equals(
                        currentUser
                                .getEmployee()
                                .getId());
    }


    /**
     * Recalculates completion percentage:
     *
     * completed active tasks
     * ------------------------ × 100
     * total active tasks
     */
    private void recalculateCompletionPercentage(
            ProjectKpaEmployeeEntity assignment) {

        Long assignmentId =
                assignment.getId();

        long totalActiveTasks =
                projectKpaTaskRepository
                        .countByKpaEmployeeAssignmentIdAndActiveTrue(
                                assignmentId);


        if (totalActiveTasks == 0) {

            assignment.setCompletionPercentage(
                    BigDecimal.ZERO);

            return;
        }


        long completedActiveTasks =
                projectKpaTaskRepository
                        .countByKpaEmployeeAssignmentIdAndStatusAndActiveTrue(
                                assignmentId,
                                TaskStatus.COMPLETED);


        BigDecimal completionPercentage =
                BigDecimal.valueOf(
                                completedActiveTasks)
                        .multiply(
                                BigDecimal.valueOf(100))
                        .divide(
                                BigDecimal.valueOf(
                                        totalActiveTasks),
                                2,
                                RoundingMode.HALF_UP);


        assignment.setCompletionPercentage(
                completionPercentage);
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


    private ProjectKpaTaskResponse toResponse(
            ProjectKpaTaskEntity task) {

        return new ProjectKpaTaskResponse(
                task.getId(),
                task.getKpaEmployeeAssignment().getId(),
                task.getTaskName(),
                task.getDescription(),
                task.getStatus(),
                task.getActive()
        );
    }

    @Override
    public void deleteTask(Long taskId) {

        ProjectKpaTaskEntity task = projectKpaTaskRepository.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Task not found with id: " + taskId));

        ProjectKpaEmployeeEntity assignment = task.getKpaEmployeeAssignment();

        projectKpaTaskRepository.delete(task);
        projectKpaTaskRepository.flush();

        recalculateCompletionPercentage(assignment);
    }
}
