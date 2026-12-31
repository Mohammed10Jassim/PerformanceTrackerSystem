package com.pt.PerformanceTracker.organization.employee.controller;

import com.pt.PerformanceTracker.common.constants.ApiMessages;
import com.pt.PerformanceTracker.common.response.ApiResponse;
import com.pt.PerformanceTracker.common.response.ApiResponseBuilder;
import com.pt.PerformanceTracker.organization.employee.dto.responseDto.EmployeeResponseDto;
import com.pt.PerformanceTracker.organization.employee.photo.Photo;
import com.pt.PerformanceTracker.organization.employee.service.EmployeePhotoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/*
 * "file" is optional for Spring only: the service then answers a missing file with a
 * message for the user instead of a technical one.
 */
@RestController
@RequestMapping("/employees")
@RequiredArgsConstructor
public class EmployeePhotoController {

    private static final String UPLOAD_HELP = "Send multipart/form-data with one part named file: JPEG, PNG or WebP, at most 2 MB. Replaces the current photo.";

    private final EmployeePhotoService photoService;

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @Operation(summary = "Photo of an employee", description = "Returns the image bytes. Allowed for everyone who may read the employee. 404 EMP-007 when there is no photo; check hasPhoto first.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "The image", content = {
            @Content(mediaType = "image/jpeg", schema = @Schema(type = "string", format = "binary")),
            @Content(mediaType = "image/png", schema = @Schema(type = "string", format = "binary")),
            @Content(mediaType = "image/webp", schema = @Schema(type = "string", format = "binary"))})
    @GetMapping("/{employeeId}/photo")
    public ResponseEntity<byte[]> getPhoto(@PathVariable Long employeeId)
    {
        Photo photo = photoService.getPhoto(employeeId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=86400")
                .body(photo.data());
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @Operation(summary = "Upload the photo of an employee", description = UPLOAD_HELP + " MANAGER: employees of the own department only.")
    @PutMapping(value = "/{employeeId}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<EmployeeResponseDto>> savePhoto(@PathVariable Long employeeId, @RequestParam(name = "file", required = false) MultipartFile file)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_PHOTO_UPDATED, photoService.savePhoto(employeeId, file)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER')")
    @Operation(summary = "Remove the photo of an employee", description = "Also 204 when there is no photo. MANAGER: employees of the own department only.")
    @DeleteMapping("/{employeeId}/photo")
    public ResponseEntity<Void> deletePhoto(@PathVariable Long employeeId)
    {
        photoService.deletePhoto(employeeId);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @Operation(summary = "Upload my own photo", description = UPLOAD_HELP)
    @PutMapping(value = "/me/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<EmployeeResponseDto>> saveOwnPhoto(@RequestParam(name = "file", required = false) MultipartFile file)
    {
        return ResponseEntity.ok(ApiResponseBuilder.success(ApiMessages.EMPLOYEE_PHOTO_UPDATED, photoService.saveOwnPhoto(file)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_ADMIN', 'MANAGER', 'EMPLOYEE')")
    @Operation(summary = "Remove my own photo", description = "Also 204 when there is no photo.")
    @DeleteMapping("/me/photo")
    public ResponseEntity<Void> deleteOwnPhoto()
    {
        photoService.deleteOwnPhoto();
        return ResponseEntity.noContent().build();
    }
}
