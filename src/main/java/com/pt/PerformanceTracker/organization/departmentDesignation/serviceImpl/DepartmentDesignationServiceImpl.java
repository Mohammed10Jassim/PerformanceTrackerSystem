package com.pt.PerformanceTracker.organization.departmentDesignation.serviceImpl;

import java.util.Map;
import com.pt.PerformanceTracker.security.access.AccessScopeService;
import com.pt.PerformanceTracker.common.util.DeletionGuard;
import com.pt.PerformanceTracker.organization.departmentDesignation.dto.requestDto.UpdateDepartmentDesignationRequestDto;
import com.pt.PerformanceTracker.common.exception.DuplicateResourceException;
import com.pt.PerformanceTracker.common.exception.ResourceAlreadyActiveException;
import com.pt.PerformanceTracker.common.exception.ResourceAlreadyInactiveException;
import com.pt.PerformanceTracker.common.exception.ResourceNotFoundException;
import com.pt.PerformanceTracker.common.exception.code.ErrorCode;
import com.pt.PerformanceTracker.organization.department.entity.DepartmentEntity;
import com.pt.PerformanceTracker.organization.department.repository.DepartmentRepository;
import com.pt.PerformanceTracker.organization.departmentDesignation.dto.requestDto.CreateDepartmentDesignationRequestDto;
import com.pt.PerformanceTracker.organization.departmentDesignation.dto.responseDto.DepartmentDesignationResponseDto;
import com.pt.PerformanceTracker.organization.departmentDesignation.entity.DepartmentDesignationEntity;
import com.pt.PerformanceTracker.organization.departmentDesignation.mapper.DepartmentDesignationMapper;
import com.pt.PerformanceTracker.organization.departmentDesignation.repository.DepartmentDesignationRepository;
import com.pt.PerformanceTracker.organization.departmentDesignation.service.DepartmentDesignationService;
import com.pt.PerformanceTracker.organization.departmentDesignation.specification.DepartmentDesignationSpecification;
import com.pt.PerformanceTracker.organization.designation.entity.DesignationEntity;
import com.pt.PerformanceTracker.organization.designation.repository.DesignationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class DepartmentDesignationServiceImpl implements DepartmentDesignationService {

    private final DepartmentDesignationRepository departmentDesignationRepository;
    private final DepartmentRepository departmentRepository;
    private final DesignationRepository designationRepository;
    private final DepartmentDesignationMapper departmentDesignationMapper;
    private final AccessScopeService accessScopeService;

    @Override
    public DepartmentDesignationResponseDto createDepartmentDesignation(CreateDepartmentDesignationRequestDto request)
    {
        DepartmentEntity department = getDepartment(request.getDepartmentId());

        DesignationEntity designation = getDesignation(request.getDesignationId());

        validateDepartmentDesignationMapping(request.getDepartmentId(), request.getDesignationId());

        DepartmentDesignationEntity entity = DepartmentDesignationEntity.builder().department(department).designation(designation).build();

        DepartmentDesignationEntity savedEntity = departmentDesignationRepository.save(entity);

        log.info("Department [{}] mapped with Designation [{}]", department.getDepartmentName(), designation.getDesignationName());

        return departmentDesignationMapper.toResponse(savedEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public DepartmentDesignationResponseDto getDepartmentDesignationById(Long id)
    {
        return departmentDesignationMapper.toResponse(getDepartmentDesignationEntity(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DepartmentDesignationResponseDto> getDepartmentDesignations(Long departmentId, Long designationId, boolean activeOnly, Pageable pageable) {

        Specification<DepartmentDesignationEntity> specification = Specification.where(DepartmentDesignationSpecification.hasDepartmentId(departmentId)).and(DepartmentDesignationSpecification.hasDesignationId(designationId)).and(DepartmentDesignationSpecification.isActive(activeOnly));
        return departmentDesignationRepository.findAll(specification, pageable).map(departmentDesignationMapper::toResponse);
    }


    @Override
    public DepartmentDesignationResponseDto activateDepartmentDesignation(Long id) {

        DepartmentDesignationEntity entity = getDepartmentDesignationEntity(id);

        if (Boolean.TRUE.equals(entity.getActive()))
        {
            throw new ResourceAlreadyActiveException(ErrorCode.DEPARTMENT_DESIGNATION_ALREADY_ACTIVE, "Department Designation");
        }

        entity.setActive(true);

        return departmentDesignationMapper.toResponse(departmentDesignationRepository.save(entity));
    }

    @Override
    public DepartmentDesignationResponseDto deactivateDepartmentDesignation(Long id) {

        DepartmentDesignationEntity entity = getDepartmentDesignationEntity(id);

        if (Boolean.FALSE.equals(entity.getActive()))
        {
            throw new ResourceAlreadyInactiveException(ErrorCode.DEPARTMENT_DESIGNATION_ALREADY_INACTIVE, "Department Designation");
        }

        entity.setActive(false);

        return departmentDesignationMapper.toResponse(departmentDesignationRepository.save(entity));
    }


    private DepartmentEntity getDepartment(Long departmentId)
    {
        return departmentRepository.findById(departmentId).orElseThrow(() -> new ResourceNotFoundException(ErrorCode.DEPARTMENT_NOT_FOUND, "Department", "id", departmentId));
    }

    private DesignationEntity getDesignation(Long designationId)
    {
        return designationRepository.findById(designationId).orElseThrow(() -> new ResourceNotFoundException(ErrorCode.DESIGNATION_NOT_FOUND, "Designation", "id", designationId));
    }

    private DepartmentDesignationEntity getDepartmentDesignationEntity(Long id) {

        return departmentDesignationRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException(ErrorCode.DEPARTMENT_DESIGNATION_NOT_FOUND, "Department Designation", "id", id));
    }

    private void validateDepartmentDesignationMapping(Long departmentId, Long designationId)
    {
        if (departmentDesignationRepository.existsByDepartmentIdAndDesignationId(departmentId, designationId))
        {
            throw new DuplicateResourceException(ErrorCode.DEPARTMENT_DESIGNATION_ALREADY_EXISTS, "Department Designation Mapping", "departmentId/designationId", departmentId + "/" + designationId);
        }
    }

    /*
     * Employees point to this link, so changing a used one would silently move
     * them to another department or designation. Only unused links can change.
     */
    @Override
    public DepartmentDesignationResponseDto updateDepartmentDesignation(Long id, UpdateDepartmentDesignationRequestDto request)
    {
        DepartmentDesignationEntity entity = getDepartmentDesignationEntity(id);

        Long departmentId = request.departmentId() != null ? request.departmentId() : entity.getDepartment().getId();
        Long designationId = request.designationId() != null ? request.designationId() : entity.getDesignation().getId();

        // Managers may only change links inside their own department.
        if (!accessScopeService.isAdminOrHrAdmin())
        {
            accessScopeService.validateDepartmentAccess(entity.getDepartment().getId());
            accessScopeService.validateDepartmentAccess(departmentId);
        }

        if (departmentId.equals(entity.getDepartment().getId()) && designationId.equals(entity.getDesignation().getId()))
        {
            return departmentDesignationMapper.toResponse(entity);
        }

        DeletionGuard.requireUnused("Department designation", "changed", Map.of("employees", departmentDesignationRepository.countEmployees(id)));

        DepartmentEntity department = getDepartment(departmentId);
        DesignationEntity designation = getDesignation(designationId);

        validateDepartmentDesignationMapping(departmentId, designationId);

        entity.setDepartment(department);
        entity.setDesignation(designation);

        return departmentDesignationMapper.toResponse(departmentDesignationRepository.saveAndFlush(entity));
    }


    @Override
    public void deleteDepartmentDesignation(Long id)
    {
        DepartmentDesignationEntity entity = getDepartmentDesignationEntity(id);

        DeletionGuard.requireUnused("Department designation", Map.of("employees", departmentDesignationRepository.countEmployees(id)));

        departmentDesignationRepository.delete(entity);
        departmentDesignationRepository.flush();

        log.info("Department designation permanently deleted. Id: {}", id);
    }
}
