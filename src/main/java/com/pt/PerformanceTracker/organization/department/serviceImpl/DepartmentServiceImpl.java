package com.pt.PerformanceTracker.organization.department.serviceImpl;

import java.util.Map;
import com.pt.PerformanceTracker.security.access.AccessScopeService;
import com.pt.PerformanceTracker.common.util.DeletionGuard;
import com.pt.PerformanceTracker.organization.department.dto.requestDto.PatchDepartmentRequestDto;
import com.pt.PerformanceTracker.common.exception.DuplicateResourceException;
import com.pt.PerformanceTracker.common.exception.ResourceAlreadyActiveException;
import com.pt.PerformanceTracker.common.exception.ResourceAlreadyInactiveException;
import com.pt.PerformanceTracker.common.exception.ResourceNotFoundException;
import com.pt.PerformanceTracker.common.exception.code.ErrorCode;
import com.pt.PerformanceTracker.organization.department.dto.requestDto.CreateDepartmentRequestDto;
import com.pt.PerformanceTracker.organization.department.dto.requestDto.UpdateDepartmentRequestDto;
import com.pt.PerformanceTracker.organization.department.dto.responseDto.DepartmentResponseDto;
import com.pt.PerformanceTracker.organization.department.entity.DepartmentEntity;
import com.pt.PerformanceTracker.organization.department.mapper.DepartmentMapper;
import com.pt.PerformanceTracker.organization.department.repository.DepartmentRepository;
import com.pt.PerformanceTracker.organization.department.service.DepartmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class DepartmentServiceImpl implements DepartmentService
{

    private final DepartmentRepository departmentRepository;
    private final DepartmentMapper departmentMapper;
    private final AccessScopeService accessScopeService;

    @Override
    public DepartmentResponseDto createDepartment(CreateDepartmentRequestDto departmentRequestDto)
    {

        log.info("Creating Department : {}", departmentRequestDto.getDepartmentName());

        validateDepartmentName(departmentRequestDto.getDepartmentName());

        DepartmentEntity department = departmentMapper.toEntity(departmentRequestDto);

        department.setDepartmentCode(departmentRepository.getNextDepartmentCode());

        DepartmentEntity savedDepartment = departmentRepository.save(department);

        log.info(
                "Department Created Successfully. Code: {}, Name: {}",
                department.getDepartmentCode(),
                department.getDepartmentName()
        );

        return departmentMapper.toResponse(savedDepartment);
    }

    @Override
    public DepartmentResponseDto updateDepartment(Long departmentId, UpdateDepartmentRequestDto request)
    {

        DepartmentEntity department = getDepartmentEntity(departmentId);

        // Managers may update only their own department.
        if (!accessScopeService.isAdminOrHrAdmin())
        {
            accessScopeService.validateDepartmentAccess(departmentId);
        }

        validateDepartmentNameForUpdate(departmentId, request.getDepartmentName());

        departmentMapper.updateDepartmentFromRequest(request, department);

        DepartmentEntity updatedDepartment = departmentRepository.save(department);

        log.info("Updating Department Id : {}", departmentId);

        return departmentMapper.toResponse(updatedDepartment);
    }

    @Override
    @Transactional(readOnly = true)
    public DepartmentResponseDto getDepartmentById(Long departmentId)
    {
        return departmentMapper.toResponse(getDepartmentEntity(departmentId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DepartmentResponseDto> getAllDepartments(boolean activeOnly) {

        List<DepartmentEntity> departments;

        if (activeOnly)
        {
            departments = departmentRepository.findByActiveTrue();
        }
        else
        {
            departments = departmentRepository.findAll();
        }

        return departmentMapper.toResponseList(departments);
    }

    @Override
    public DepartmentResponseDto activateDepartment(Long departmentId) {

        DepartmentEntity department = getDepartmentEntity(departmentId);

        if (Boolean.TRUE.equals(department.getActive()))
        {
            throw new ResourceAlreadyActiveException(ErrorCode.DEPARTMENT_ALREADY_ACTIVE, "Department");
        }

        department.setActive(true);

        log.info("Activating Department Id : {}", departmentId);

        return departmentMapper.toResponse(departmentRepository.save(department));
    }

    @Override
    public DepartmentResponseDto deactivateDepartment(Long departmentId) {

        DepartmentEntity department = getDepartmentEntity(departmentId);

        if (Boolean.FALSE.equals(department.getActive()))
        {
            throw new ResourceAlreadyInactiveException(ErrorCode.DEPARTMENT_ALREADY_INACTIVE, "Department");
        }

        department.setActive(false);

        log.info("Deactivating Department Id : {}", departmentId);

        return departmentMapper.toResponse(departmentRepository.save(department));
    }


    @Override
    public DepartmentResponseDto patchDepartment(Long departmentId, PatchDepartmentRequestDto request)
    {
        String name = request.departmentName() != null ? request.departmentName().trim() : getDepartmentEntity(departmentId).getDepartmentName();

        return updateDepartment(departmentId, UpdateDepartmentRequestDto.builder().departmentName(name).description(request.description()).build());
    }


    @Override
    public void deleteDepartment(Long departmentId)
    {
        DepartmentEntity department = getDepartmentEntity(departmentId);

        DeletionGuard.requireUnused("Department", Map.of(
                "designations", departmentRepository.countDesignationLinks(departmentId),
                "projects", departmentRepository.countProjectLinks(departmentId),
                "employees", departmentRepository.countEmployees(departmentId)));

        departmentRepository.delete(department);
        departmentRepository.flush();

        log.info("Department permanently deleted. Id: {}", departmentId);
    }


    private DepartmentEntity getDepartmentEntity(Long departmentId)
    {
        return departmentRepository.findById(departmentId).orElseThrow(() -> new ResourceNotFoundException(ErrorCode.DEPARTMENT_NOT_FOUND, "Department", "id", departmentId));
    }

    private void validateDepartmentName(String departmentName) {

        if (departmentRepository.existsByDepartmentNameIgnoreCase(departmentName))
        {
            throw new DuplicateResourceException(ErrorCode.DEPARTMENT_ALREADY_EXISTS, "Department", "name", departmentName);
        }
    }

    private void validateDepartmentNameForUpdate(Long departmentId, String departmentName)
    {

        departmentRepository.findByDepartmentNameIgnoreCase(departmentName).ifPresent(existingDepartment -> {

                    if (!existingDepartment.getId().equals(departmentId))
                    {
                        throw new DuplicateResourceException(ErrorCode.DEPARTMENT_ALREADY_EXISTS, "Department", "name", departmentName);
                    }

                });
    }

}