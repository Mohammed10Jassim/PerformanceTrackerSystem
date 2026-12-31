package com.pt.PerformanceTracker.organization.designation.serviceImpl;

import com.pt.PerformanceTracker.common.util.DeletionGuard;
import com.pt.PerformanceTracker.organization.designation.dto.requestDto.PatchDesignationRequestDto;
import com.pt.PerformanceTracker.common.exception.DuplicateResourceException;
import com.pt.PerformanceTracker.common.exception.ResourceAlreadyActiveException;
import com.pt.PerformanceTracker.common.exception.ResourceAlreadyInactiveException;
import com.pt.PerformanceTracker.common.exception.ResourceNotFoundException;
import com.pt.PerformanceTracker.common.exception.code.ErrorCode;
import com.pt.PerformanceTracker.organization.department.entity.DepartmentEntity;
import com.pt.PerformanceTracker.organization.department.repository.DepartmentRepository;
import com.pt.PerformanceTracker.organization.departmentDesignation.entity.DepartmentDesignationEntity;
import com.pt.PerformanceTracker.organization.departmentDesignation.repository.DepartmentDesignationRepository;
import com.pt.PerformanceTracker.organization.designation.dto.requestDto.CreateDesignationRequestDto;
import com.pt.PerformanceTracker.organization.designation.dto.requestDto.UpdateDesignationRequestDto;
import com.pt.PerformanceTracker.organization.designation.dto.responseDto.DesignationResponseDto;
import com.pt.PerformanceTracker.organization.designation.entity.DesignationEntity;
import com.pt.PerformanceTracker.organization.designation.mapper.DesignationMapper;
import com.pt.PerformanceTracker.organization.designation.repository.DesignationRepository;
import com.pt.PerformanceTracker.organization.designation.service.DesignationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class DesignationServiceImpl implements DesignationService {

    private final DesignationRepository designationRepository;
    private final DesignationMapper designationMapper;
    private final DepartmentRepository departmentRepository;
    private final DepartmentDesignationRepository departmentDesignationRepository;


    @Override
    public DesignationResponseDto createDesignation(
            CreateDesignationRequestDto request
    ) {

        validateDesignationName(request.getDesignationName());

        Set<Long> departmentIds = request.getDepartmentIds();

        List<DepartmentEntity> departments = new ArrayList<>();

        if (departmentIds != null && !departmentIds.isEmpty()) {

            for (Long departmentId : departmentIds) {

                DepartmentEntity departmentEntity =
                        departmentRepository.findById(departmentId)
                                .orElseThrow(() ->
                                        new ResourceNotFoundException(
                                                ErrorCode.DEPARTMENT_NOT_FOUND,
                                                "Department",
                                                "id",
                                                departmentId
                                        )
                                );

                departments.add(departmentEntity);
            }
        }

        DesignationEntity designationEntity =
                designationMapper.toEntity(request);

        DesignationEntity savedEntity =
                designationRepository.save(designationEntity);


        /*
         * Create DepartmentDesignation mappings.
         */
        for (DepartmentEntity departmentEntity : departments) {

            DepartmentDesignationEntity mapping =
                    DepartmentDesignationEntity.builder()
                            .department(departmentEntity)
                            .designation(savedEntity)
                            .build();

            departmentDesignationRepository.save(mapping);
        }

        return buildDesignationResponse(savedEntity);
    }


    @Override
    public DesignationResponseDto updateDesignation(
            Long designationId,
            UpdateDesignationRequestDto request
    ) {

        DesignationEntity designation =
                getDesignationEntity(designationId);

        validateDesignationNameForUpdate(
                designationId,
                request.getDesignationName()
        );

        designationMapper.updateDesignationFromRequest(
                request,
                designation
        );

        DesignationEntity savedEntity =
                designationRepository.save(designation);

        return buildDesignationResponse(savedEntity);
    }


    @Override
    @Transactional(readOnly = true)
    public DesignationResponseDto getDesignationById(
            Long designationId
    ) {

        DesignationEntity designation =
                getDesignationEntity(designationId);

        return buildDesignationResponse(designation);
    }


    @Override
    @Transactional(readOnly = true)
    public Page<DesignationResponseDto> getAllDesignations(
            boolean activeOnly,
            Pageable pageable
    ) {

        Page<DesignationEntity> designations;

        if (activeOnly) {

            designations =
                    designationRepository.findByActiveTrue(pageable);

        } else {

            designations =
                    designationRepository.findAll(pageable);
        }

        if (designations.isEmpty()) {
            return designations.map(this::buildDesignationResponse);
        }

        // One query for the mappings of the whole page instead of one per designation.
        Map<Long, List<DepartmentDesignationEntity>> mappingsByDesignationId =
                departmentDesignationRepository
                        .findAllByDesignationIdIn(
                                designations.stream()
                                        .map(DesignationEntity::getId)
                                        .toList()
                        )
                        .stream()
                        .collect(Collectors.groupingBy(
                                mapping -> mapping.getDesignation().getId()
                        ));

        return designations.map(designation ->
                buildDesignationResponse(
                        designation,
                        mappingsByDesignationId.getOrDefault(
                                designation.getId(),
                                List.of()
                        )
                )
        );
    }


    @Override
    public DesignationResponseDto activateDesignation(
            Long designationId
    ) {

        DesignationEntity designation =
                getDesignationEntity(designationId);

        if (Boolean.TRUE.equals(designation.getActive())) {

            throw new ResourceAlreadyActiveException(
                    ErrorCode.DESIGNATION_ALREADY_ACTIVE,
                    designation.getDesignationName()
            );
        }

        designation.setActive(true);

        log.info(
                "Designation Activated : {}",
                designation.getDesignationName()
        );

        DesignationEntity savedDesignation =
                designationRepository.save(designation);

        return buildDesignationResponse(savedDesignation);
    }


    @Override
    public DesignationResponseDto deactivateDesignation(
            Long designationId
    ) {

        DesignationEntity designationEntity =
                getDesignationEntity(designationId);

        if (Boolean.FALSE.equals(designationEntity.getActive())) {

            throw new ResourceAlreadyInactiveException(
                    ErrorCode.DESIGNATION_ALREADY_INACTIVE,
                    designationEntity.getDesignationName()
            );
        }

        designationEntity.setActive(false);

        log.info(
                "Designation Deactivated : {}",
                designationEntity.getDesignationName()
        );

        DesignationEntity savedDesignation =
                designationRepository.save(designationEntity);

        return buildDesignationResponse(savedDesignation);
    }


    /**
     * Builds the complete designation response including
     * department and department-designation mapping IDs.
     */
    private DesignationResponseDto buildDesignationResponse(
            DesignationEntity designation
    ) {

        return buildDesignationResponse(
                designation,
                departmentDesignationRepository
                        .findAllByDesignationId(designation.getId())
        );
    }

    private DesignationResponseDto buildDesignationResponse(
            DesignationEntity designation,
            List<DepartmentDesignationEntity> mappings
    ) {

        DesignationResponseDto response =
                designationMapper.toResponse(designation);

        response.setDepartmentIds(
                mappings.stream()
                        .map(mapping ->
                                mapping.getDepartment().getId()
                        )
                        .toList()
        );

        response.setDepartmentDesignationIds(
                mappings.stream()
                        .map(DepartmentDesignationEntity::getId)
                        .toList()
        );

        return response;
    }


    private DesignationEntity getDesignationEntity(
            Long designationId
    ) {

        return designationRepository.findById(designationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                ErrorCode.DESIGNATION_NOT_FOUND,
                                "Designation",
                                "id",
                                designationId
                        )
                );
    }


    private void validateDesignationName(
            String designationName
    ) {

        if (designationRepository
                .existsByDesignationNameIgnoreCase(designationName)) {

            throw new DuplicateResourceException(
                    ErrorCode.DESIGNATION_ALREADY_EXISTS,
                    "Designation",
                    "designationName",
                    designationName
            );
        }
    }


    private void validateDesignationNameForUpdate(
            Long designationId,
            String designationName
    ) {

        designationRepository
                .findByDesignationNameIgnoreCase(designationName)
                .ifPresent(existingDesignation -> {

                    if (!existingDesignation
                            .getId()
                            .equals(designationId)) {

                        throw new DuplicateResourceException(
                                ErrorCode.DESIGNATION_ALREADY_EXISTS,
                                "Designation",
                                "id",
                                designationId
                        );
                    }
                });
    }

    @Override
    public DesignationResponseDto patchDesignation(Long designationId, PatchDesignationRequestDto request)
    {
        UpdateDesignationRequestDto update = new UpdateDesignationRequestDto();
        update.setDesignationName(request.designationName() != null ? request.designationName().trim() : getDesignationEntity(designationId).getDesignationName());
        update.setDescription(request.description());

        return updateDesignation(designationId, update);
    }


    @Override
    public void deleteDesignation(Long designationId)
    {
        DesignationEntity designation = getDesignationEntity(designationId);

        DeletionGuard.requireUnused("Designation", Map.of("departments", designationRepository.countDepartmentLinks(designationId)));

        designationRepository.delete(designation);
        designationRepository.flush();

        log.info("Designation permanently deleted. Id: {}", designationId);
    }
}
