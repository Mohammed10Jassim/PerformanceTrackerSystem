package com.pt.PerformanceTracker.organization.employee.serviceImpl;

import com.pt.PerformanceTracker.common.exception.InvalidFieldException;
import com.pt.PerformanceTracker.common.exception.ResourceNotFoundException;
import com.pt.PerformanceTracker.common.exception.code.ErrorCode;
import com.pt.PerformanceTracker.organization.employee.dto.responseDto.EmployeeResponseDto;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeePhotoEntity;
import com.pt.PerformanceTracker.organization.employee.mapper.EmployeeMapper;
import com.pt.PerformanceTracker.organization.employee.photo.Photo;
import com.pt.PerformanceTracker.organization.employee.photo.PhotoCleaner;
import com.pt.PerformanceTracker.organization.employee.photo.PhotoMessages;
import com.pt.PerformanceTracker.organization.employee.repository.EmployeePhotoRepository;
import com.pt.PerformanceTracker.organization.employee.repository.EmployeeRepository;
import com.pt.PerformanceTracker.organization.employee.service.EmployeePhotoService;
import com.pt.PerformanceTracker.organization.employee.service.EmployeeService;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.security.access.AccessScopeService;
import com.pt.PerformanceTracker.security.service.CustomUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class EmployeePhotoServiceImpl implements EmployeePhotoService
{

    /* Same limit as spring.servlet.multipart.max-file-size. */
    private static final long MAX_BYTES = 2 * 1024 * 1024;

    private final EmployeePhotoRepository photoRepository;

    private final EmployeeRepository employeeRepository;

    private final EmployeeMapper employeeMapper;

    private final EmployeeService employeeService;

    private final AccessScopeService accessScopeService;

    private final CustomUserService customUserService;


    @Override
    @Transactional(readOnly = true)
    public Photo getPhoto(Long employeeId)
    {
        getEmployee(employeeId);

        // Whoever may read the employee may see the photo: this call refuses everyone else.
        employeeService.getEmployeeById(employeeId);

        return photoRepository.findByEmployeeId(employeeId)
                .map(photo -> new Photo(photo.getContentType(), photo.getData()))
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.EMPLOYEE_PHOTO_NOT_FOUND, "Employee " + employeeId + " has no photo."));
    }


    @Override
    public EmployeeResponseDto savePhoto(Long employeeId, MultipartFile file)
    {
        requireMayChangePhoto(getEmployee(employeeId));

        return store(employeeId, file);
    }


    @Override
    public void deletePhoto(Long employeeId)
    {
        requireMayChangePhoto(getEmployee(employeeId));

        remove(employeeId);
    }


    @Override
    public EmployeeResponseDto saveOwnPhoto(MultipartFile file)
    {
        return store(getOwnEmployeeId(), file);
    }


    @Override
    public void deleteOwnPhoto()
    {
        remove(getOwnEmployeeId());
    }


    private EmployeeResponseDto store(Long employeeId, MultipartFile file)
    {
        Photo photo = PhotoCleaner.clean(readImage(file));

        // Updating the employee first locks the row, so two uploads at once run one after the other.
        // PostgreSQL keeps microseconds; without truncating, this response would differ from later ones.
        if (employeeRepository.setPhotoUpdatedAt(employeeId, LocalDateTime.now().truncatedTo(ChronoUnit.MICROS)) == 0)
        {
            throw employeeNotFound(employeeId);
        }

        photoRepository.deletePhotoOf(employeeId);
        photoRepository.save(EmployeePhotoEntity.builder()
                .employee(employeeRepository.getReferenceById(employeeId))
                .contentType(photo.contentType())
                .data(photo.data())
                .build());

        log.info("Employee photo saved. Id: {}, type: {}, bytes: {}", employeeId, photo.contentType(), photo.data().length);

        return employeeMapper.toResponse(getEmployee(employeeId));
    }


    private void remove(Long employeeId)
    {
        employeeRepository.setPhotoUpdatedAt(employeeId, null);
        photoRepository.deletePhotoOf(employeeId);

        log.info("Employee photo removed. Id: {}", employeeId);
    }


    private byte[] readImage(MultipartFile file)
    {
        if (file == null || file.isEmpty())
        {
            throw new InvalidFieldException("file", PhotoMessages.NO_FILE);
        }

        if (file.getSize() > MAX_BYTES)
        {
            throw new InvalidFieldException("file", PhotoMessages.TOO_LARGE);
        }

        try
        {
            return file.getBytes();
        }
        catch (IOException ex)
        {
            throw new UncheckedIOException(ex);
        }
    }


    private void requireMayChangePhoto(EmployeeEntity employee)
    {
        if (accessScopeService.isAdminOrHrAdmin())
        {
            return;
        }

        UserEntity currentUser = customUserService.getCurrentUser();

        boolean ownDepartment = employee.getDepartmentDesignations().stream()
                .anyMatch(mapping -> accessScopeService.canAccessDepartment(currentUser, mapping.getDepartment().getId()));

        if (!ownDepartment)
        {
            throw new AccessDeniedException("Managers can only change photos in their own department.");
        }
    }


    /* The employee comes from the login, never from the client. */
    private Long getOwnEmployeeId()
    {
        return customUserService.getCurrentUser().getEmployee().getId();
    }


    private EmployeeEntity getEmployee(Long employeeId)
    {
        return employeeRepository.findById(employeeId).orElseThrow(() -> employeeNotFound(employeeId));
    }


    private ResourceNotFoundException employeeNotFound(Long employeeId)
    {
        return new ResourceNotFoundException(ErrorCode.EMPLOYEE_NOT_FOUND, "Employee not found with id " + employeeId + ".");
    }
}
