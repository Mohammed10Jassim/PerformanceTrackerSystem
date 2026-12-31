package com.pt.PerformanceTracker.organization.employee.serviceImpl;

import java.util.stream.Collectors;
import java.util.Objects;
import java.util.Map;
import com.pt.PerformanceTracker.common.util.DeletionGuard;
import com.pt.PerformanceTracker.organization.employee.dto.requestDto.UpdateOwnProfileRequestDto;
import com.pt.PerformanceTracker.organization.employee.dto.requestDto.PatchEmployeeRequestDto;
import com.pt.PerformanceTracker.common.exception.ResourceAlreadyExistsException;
import com.pt.PerformanceTracker.common.exception.ResourceAlreadyActiveException;
import com.pt.PerformanceTracker.common.exception.ResourceAlreadyInactiveException;
import com.pt.PerformanceTracker.common.exception.ResourceNotFoundException;
import com.pt.PerformanceTracker.common.exception.code.ErrorCode;
import com.pt.PerformanceTracker.organization.departmentDesignation.entity.DepartmentDesignationEntity;
import com.pt.PerformanceTracker.organization.departmentDesignation.repository.DepartmentDesignationRepository;
import com.pt.PerformanceTracker.organization.employee.dto.requestDto.CreateEmployeeRequestDto;
import com.pt.PerformanceTracker.organization.employee.dto.requestDto.UpdateEmployeeRequestDto;
import com.pt.PerformanceTracker.organization.employee.dto.requestDto.UpdatePhoneRequestDto;
import com.pt.PerformanceTracker.organization.employee.dto.responseDto.EmployeeResponseDto;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.organization.employee.mapper.EmployeeMapper;
import com.pt.PerformanceTracker.organization.employee.repository.EmployeeRepository;
import com.pt.PerformanceTracker.organization.employee.service.EmployeeService;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.organization.user.repository.UserRepository;
import com.pt.PerformanceTracker.security.access.AccessScopeService;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserService;
import com.pt.PerformanceTracker.security.service.CustomUserService;

import com.pt.PerformanceTracker.organization.employee.specification.EmployeeSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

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
@Slf4j
@Transactional
public class EmployeeServiceImpl implements EmployeeService
{

    private final EmployeeRepository employeeRepository;

    private final DepartmentDesignationRepository departmentDesignationRepository;

    private final EmployeeMapper employeeMapper;

    private final AccessScopeService accessScopeService;

    private final CustomUserService customUserService;

    private final UserRepository userRepository;

    private final KeycloakUserService keycloakUserService;


    @Override
    public EmployeeResponseDto createEmployee(CreateEmployeeRequestDto request)
    {
        validateEmployeeCode(request.getEmployeeCode());

        validateEmail(request.getEmail());

        Set<DepartmentDesignationEntity> departmentDesignations = getDepartmentDesignations(request.getDepartmentDesignationIds());

        validateSameDepartment(departmentDesignations);

        EmployeeEntity employee = employeeMapper.toEntity(request);

        /*
         * lastName is optional in the API (single-name employees exist), but
         * employees.last_name is NOT NULL. Store an empty string instead of
         * failing the insert with a database error.
         */
        if (employee.getLastName() == null)
        {
            employee.setLastName("");
        }
        else
        {
            employee.setLastName(employee.getLastName().trim());
        }

        employee.setDepartmentDesignations(departmentDesignations);

        EmployeeEntity savedEmployee = employeeRepository.save(employee);

        log.info("Employee created successfully. Employee Code: {}", savedEmployee.getEmployeeCode());

        return employeeMapper.toResponse(savedEmployee);
    }


    @Override
    @Transactional(readOnly = true)
    public EmployeeResponseDto getEmployeeById(Long employeeId)
    {
        EmployeeEntity employee = getEmployeeEntity(employeeId);

        if (!canViewEmployee(employee))
        {
            throw new AccessDeniedException(
                    "You do not have permission to view this employee"
            );
        }

        return employeeMapper.toResponse(employee);
    }


    @Override
    @Transactional(readOnly = true)
    public Page<EmployeeResponseDto> getEmployees(Long employeeCode, Long departmentId, Long designationId, String search, boolean activeOnly, Pageable pageable)
    {
        UserEntity currentUser = customUserService.getCurrentUser();

        Specification<EmployeeEntity> specification = Specification.where(EmployeeSpecification.hasEmployeeCode(employeeCode))
                        .and(EmployeeSpecification.hasDepartmentId(departmentId))
                        .and(EmployeeSpecification.hasDesignationId(designationId))
                        .and(EmployeeSpecification.search(search))
                        .and(EmployeeSpecification.isActive(activeOnly));

        /*
         * ADMIN and HR_ADMIN
         * Can view all employees.
         */
        if (accessScopeService.isAdmin(currentUser) || accessScopeService.isHrAdmin(currentUser))
        {
            return employeeRepository.findAll(specification, pageable).map(employeeMapper::toResponse);
        }

        /*
         * MANAGER
         * If departmentId is supplied, validate that the manager
         * has access to that department.
         */
        if (accessScopeService.hasManagementRole(currentUser))
        {
            if (departmentId != null)
            {
                accessScopeService.validateDepartmentAccess(departmentId);

                return employeeRepository.findAll(specification, pageable).map(employeeMapper::toResponse);
            }

            /*
             * Without a department filter, the query must be restricted
             * to the manager's authorized departments.
             *
             * This requires a specification that supports multiple
             * department IDs.
             */
            if (currentUser.getEmployee() == null || currentUser.getEmployee().getDepartmentDesignations() == null)
            {
                return Page.empty(pageable);
            }

            Set<Long> authorizedDepartmentIds = currentUser.getEmployee()
                            .getDepartmentDesignations()
                            .stream()
                            .filter(mapping -> mapping.getDepartment() != null)
                            .map(mapping -> mapping.getDepartment().getId())
                            .collect(java.util.stream.Collectors.toSet());

            if (authorizedDepartmentIds.isEmpty())
            {
                return Page.empty(pageable);
            }

            specification = specification.and(EmployeeSpecification.hasDepartmentIds(authorizedDepartmentIds)
            );

            return employeeRepository.findAll(specification, pageable).map(employeeMapper::toResponse);
        }

        /*
         * EMPLOYEE
         * Ignore any employeeId/departmentId supplied by the client.
         * Restrict the result to the authenticated employee.
         */
        if (currentUser.getEmployee() == null)
        {
            return Page.empty(pageable);
        }

        Long currentEmployeeId = currentUser.getEmployee().getId();

        specification = specification.and(EmployeeSpecification.hasEmployeeId(currentEmployeeId));

        return employeeRepository.findAll(specification, pageable).map(employeeMapper::toResponse);
    }


    @Override
    public EmployeeResponseDto updateEmployee(Long employeeId, UpdateEmployeeRequestDto request)
    {
        EmployeeEntity employee = getEmployeeEntity(employeeId);

        boolean admin = accessScopeService.isAdminOrHrAdmin();

        if (!admin)
        {
            validateManagerUpdate(employee, request);
        }

        Set<DepartmentDesignationEntity> mappings = getDepartmentDesignations(request.getDepartmentDesignationIds());

        validateSameDepartment(mappings);

        // A manager cannot move an employee into another department.
        if (!admin)
        {
            accessScopeService.validateDepartmentAccess(mappings.iterator().next().getDepartment().getId());
        }

        employeeMapper.updateEmployeeFromRequest(request, employee);

        employee.setDepartmentDesignations(mappings);

        EmployeeEntity updated = employeeRepository.save(employee);

        copyNameToUserAccount(updated);

        log.info("Employee updated successfully. Id: {}", employeeId);

        return employeeMapper.toResponse(updated);
    }



    @Override
    public EmployeeResponseDto updateOwnPhone(UpdatePhoneRequestDto request)
    {
        EmployeeEntity employee = getOwnEmployee();

        employee.setPhone(employeeMapper.emptyToNull(request.getPhone()));

        EmployeeEntity updated = employeeRepository.save(employee);

        log.info("Employee updated their own phone. Id: {}", updated.getId());

        return employeeMapper.toResponse(updated);
    }



    @Override
    public EmployeeResponseDto activateEmployee(Long employeeId)
    {
        EmployeeEntity employee = getEmployeeEntity(employeeId);

        if(Boolean.TRUE.equals(employee.getActive()))
        {
            throw new ResourceAlreadyActiveException(ErrorCode.EMPLOYEE_ALREADY_ACTIVE, "Employee");
        }
        employee.setActive(true);
        EmployeeEntity savedEmployee = employeeRepository.save(employee);

        // Deactivation blocked the login, so reactivation restores it.
        updateLoginEnabled(employeeId, true);

        return employeeMapper.toResponse(savedEmployee);
    }



    @Override
    public EmployeeResponseDto deactivateEmployee(Long employeeId)
    {
        EmployeeEntity employee = getEmployeeEntity(employeeId);

        if(Boolean.FALSE.equals(employee.getActive()))
        {
            throw new ResourceAlreadyInactiveException(ErrorCode.EMPLOYEE_ALREADY_INACTIVE, "Employee");
        }
        employee.setActive(false);

        EmployeeEntity savedEmployee = employeeRepository.save(employee);

        // A deactivated employee must also lose their login.
        updateLoginEnabled(employeeId, false);

        return employeeMapper.toResponse(savedEmployee);
    }



    /*
     * Enables or disables the login of the employee, if they have one. Flush the PMS change
     * first; if Keycloak then fails, the transaction rolls back so both stay in sync.
     */
    private void updateLoginEnabled(Long employeeId, boolean enabled)
    {
        userRepository.findByEmployeeId(employeeId).ifPresent(user ->
        {
            user.setEnabled(enabled);
            userRepository.saveAndFlush(user);
            keycloakUserService.updateUserEnabled(user.getKeycloakId(), enabled);
        });
    }

    @Override
    public EmployeeResponseDto patchEmployee(Long employeeId, PatchEmployeeRequestDto request)
    {
        EmployeeEntity employee = getEmployeeEntity(employeeId);

        Set<Long> designationIds = request.departmentDesignationIds() != null ? request.departmentDesignationIds() : designationIds(employee);

        if (designationIds.isEmpty())
        {
            throw new IllegalArgumentException("departmentDesignationIds is required because this employee has no designation yet.");
        }

        UpdateEmployeeRequestDto update = new UpdateEmployeeRequestDto();
        update.setFirstName(request.firstName() != null ? request.firstName().trim() : employee.getFirstName());
        update.setLastName(request.lastName() != null ? request.lastName().trim() : employee.getLastName());
        update.setPhone(request.phone());
        update.setJoiningDate(request.joiningDate() != null ? request.joiningDate() : employee.getJoiningDate());
        update.setDepartmentDesignationIds(designationIds);

        return updateEmployee(employeeId, update);
    }


    @Override
    @Transactional(readOnly = true)
    public EmployeeResponseDto getOwnProfile()
    {
        return employeeMapper.toResponse(getOwnEmployee());
    }


    @Override
    public EmployeeResponseDto updateOwnProfile(UpdateOwnProfileRequestDto request)
    {
        EmployeeEntity employee = getOwnEmployee();

        if (request.firstName() != null)
        {
            employee.setFirstName(request.firstName().trim());
        }

        if (request.lastName() != null)
        {
            employee.setLastName(request.lastName().trim());
        }

        if (request.phone() != null)
        {
            employee.setPhone(employeeMapper.emptyToNull(request.phone()));
        }

        EmployeeEntity updated = employeeRepository.save(employee);

        copyNameToUserAccount(updated);

        log.info("Employee updated their own profile. Id: {}", updated.getId());

        return employeeMapper.toResponse(updated);
    }


    @Override
    public void deleteEmployee(Long employeeId)
    {
        EmployeeEntity employee = getEmployeeEntity(employeeId);

        DeletionGuard.requireUnused("Employee", Map.of(
                "KPA assignments", employeeRepository.countKpaAssignments(employeeId),
                "user accounts", employeeRepository.countUserAccounts(employeeId)));

        employeeRepository.delete(employee);
        employeeRepository.flush();

        log.info("Employee permanently deleted. Id: {}", employeeId);
    }


    /*
     * Managers may update employees of their own department. On their own record they are
     * limited to personal details, so they cannot change their own designation or joining date.
     */
    private void validateManagerUpdate(EmployeeEntity employee, UpdateEmployeeRequestDto request)
    {
        UserEntity currentUser = customUserService.getCurrentUser();

        boolean ownDepartment = employee.getDepartmentDesignations().stream()
                .anyMatch(mapping -> accessScopeService.canAccessDepartment(currentUser, mapping.getDepartment().getId()));

        if (!ownDepartment)
        {
            throw new AccessDeniedException("You can only update employees of your own department");
        }

        boolean ownRecord = employee.getId().equals(currentUser.getEmployee().getId());

        if (ownRecord && (!designationIds(employee).equals(request.getDepartmentDesignationIds())
                || !Objects.equals(employee.getJoiningDate(), request.getJoiningDate())))
        {
            throw new AccessDeniedException("You can only change your own name and phone. Ask HR to change your designation or joining date");
        }
    }

    private Set<Long> designationIds(EmployeeEntity employee)
    {
        return employee.getDepartmentDesignations().stream().map(DepartmentDesignationEntity::getId).collect(Collectors.toSet());
    }

    /* The employee comes from the login, never from the client. */
    private EmployeeEntity getOwnEmployee()
    {
        return getEmployeeEntity(customUserService.getCurrentUser().getEmployee().getId());
    }

    /* The user account keeps a copy of the name; the Keycloak sync copies it the same way. */
    private void copyNameToUserAccount(EmployeeEntity employee)
    {
        userRepository.findByEmployeeId(employee.getId()).ifPresent(user ->
        {
            user.setFirstName(employee.getFirstName());
            user.setLastName(employee.getLastName());
        });
    }


    private EmployeeEntity getEmployeeEntity(Long id)
    {
        return employeeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException(ErrorCode.EMPLOYEE_NOT_FOUND, "Employee","id",id));
    }

    private void validateEmployeeCode(Long employeeCode)
    {
        if(employeeRepository.existsByEmployeeCode(employeeCode))
        {
            throw new ResourceAlreadyExistsException(ErrorCode.EMPLOYEE_CODE_ALREADY_EXISTS,"Employee Code");
        }
    }



    private void validateEmail(String email)
    {
        if(employeeRepository.existsByEmailIgnoreCase(email))
        {
            throw new ResourceAlreadyExistsException(ErrorCode.EMPLOYEE_EMAIL_ALREADY_EXISTS, "Email");
        }
    }



    private Set<DepartmentDesignationEntity> getDepartmentDesignations(Set<Long> ids)
    {
        Set<DepartmentDesignationEntity> mappings = new HashSet<>(departmentDesignationRepository.findAllById(ids));

        if(mappings.size() != ids.size())
        {
            throw new ResourceNotFoundException(ErrorCode.DEPARTMENT_DESIGNATION_NOT_FOUND, "Department Designation","ids",ids);
        }
        return mappings;
    }



    private void validateSameDepartment(Set<DepartmentDesignationEntity> mappings)
    {
        Long departmentId = mappings.iterator().next().getDepartment().getId();

        boolean invalid = mappings.stream().anyMatch(mapping -> !mapping.getDepartment().getId().equals(departmentId));

        if(invalid)
        {
            throw new IllegalArgumentException("Employee designations must belong to the same department.");
        }
    }

    private boolean canViewEmployee(EmployeeEntity employee)
    {
        UserEntity currentUser = customUserService.getCurrentUser();

        if (accessScopeService.isAdmin(currentUser) || accessScopeService.isHrAdmin(currentUser))
        {
            return true;
        }

        if (accessScopeService.hasManagementRole(currentUser))
        {
            return employee.getDepartmentDesignations()
                    .stream()
                    .anyMatch(mapping ->
                            accessScopeService.canAccessDepartment(
                                    currentUser,
                                    mapping.getDepartment().getId()
                            )
                    );
        }

        return currentUser.getEmployee() != null
                && employee.getId().equals(currentUser.getEmployee().getId());
    }
}
