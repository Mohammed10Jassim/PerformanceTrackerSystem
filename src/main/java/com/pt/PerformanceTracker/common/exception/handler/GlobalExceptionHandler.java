package com.pt.PerformanceTracker.common.exception.handler;

import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.dao.OptimisticLockingFailureException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.ProcessingException;
import com.pt.PerformanceTracker.common.exception.BaseException;
import com.pt.PerformanceTracker.common.exception.InvalidFieldException;
import com.pt.PerformanceTracker.organization.employee.photo.PhotoMessages;
import com.pt.PerformanceTracker.common.exception.code.ErrorCode;
import com.pt.PerformanceTracker.common.exception.response.ErrorResponse;
import com.pt.PerformanceTracker.common.exception.response.ValidationErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/* Errors are always JSON, also for a client that asked only for an image. */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(BaseException.class)
    public ResponseEntity<ErrorResponse> handleBaseException(BaseException ex, HttpServletRequest request)
    {
        HttpStatus status = resolveHttpStatus(ex);

        log.warn("""
                Business Exception Occurred
                URL        : {}
                Method     : {}
                Error Code : {}
                Message    : {}
                """,
                request.getRequestURI(),
                request.getMethod(),
                ex.getErrorCode().getCode(),
                ex.getMessage());

        return buildErrorResponse(ex, status, request);
    }


    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ValidationErrorResponse> handleValidationException(MethodArgumentNotValidException ex, HttpServletRequest request)
    {
        Map<String, String> validationErrors = new LinkedHashMap<>();

        for (FieldError fieldError : ex.getBindingResult().getFieldErrors())
        {
            validationErrors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }

        return buildValidationResponse(ErrorCode.VALIDATION_FAILED.getDefaultMessage(), validationErrors, request);
    }


    @ExceptionHandler(InvalidFieldException.class)
    public ResponseEntity<ValidationErrorResponse> handleInvalidField(InvalidFieldException ex, HttpServletRequest request)
    {
        return buildValidationResponse(ex.getMessage(), Map.of(ex.getField(), ex.getMessage()), request);
    }


    /* Raised while the upload is read, before the controller runs. Photos are the only uploads. */
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ValidationErrorResponse> handleUnreadableUpload(MultipartException ex, HttpServletRequest request)
    {
        String message = ex instanceof MaxUploadSizeExceededException ? PhotoMessages.TOO_LARGE : PhotoMessages.NO_FILE;
        return buildValidationResponse(message, Map.of("file", message), request);
    }


    private ResponseEntity<ValidationErrorResponse> buildValidationResponse(String message, Map<String, String> validationErrors, HttpServletRequest request)
    {
        ValidationErrorResponse response = ValidationErrorResponse.builder()
                        .timestamp(LocalDateTime.now())
                        .status(HttpStatus.BAD_REQUEST.value())
                        .error(HttpStatus.BAD_REQUEST.getReasonPhrase())
                        .errorCode(ErrorCode.VALIDATION_FAILED.getCode())
                        .message(message)
                        .path(request.getRequestURI())
                        .traceId(generateTraceId())
                        .validationErrors(validationErrors)
                        .build();

        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON).body(response);
    }


    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleInvalidJson(HttpMessageNotReadableException ex, HttpServletRequest request)
    {
        return buildGenericResponse(HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST, "Malformed JSON request.", request);
    }


    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException ex, HttpServletRequest request)
    {
        return buildGenericResponse(HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST, ex.getParameterName() + " parameter is missing.", request);
    }


    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request)
    {
        return buildGenericResponse(HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST, "Invalid value for parameter : " + ex.getName(), request);
    }


    /*
     * Services signal business-rule violations with IllegalArgumentException /
     * IllegalStateException (e.g. "Project not found with id: 5",
     * "Project is already active"). These are client errors, not server errors,
     * so they are mapped to 404 / 409 / 400 instead of falling through to 500.
     * The response message is unchanged, so the frontend keeps showing the same text.
     */
    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<ErrorResponse> handleBusinessRuleViolation(RuntimeException ex, HttpServletRequest request)
    {
        String message = ex.getMessage() == null ? ErrorCode.BAD_REQUEST.getDefaultMessage() : ex.getMessage();
        String normalized = message.toLowerCase(Locale.ROOT);

        HttpStatus status;
        if (normalized.contains("not found"))
        {
            status = HttpStatus.NOT_FOUND;
        }
        else if (normalized.contains("already exists") || normalized.contains("already assigned"))
        {
            status = HttpStatus.CONFLICT;
        }
        else
        {
            status = HttpStatus.BAD_REQUEST;
        }

        log.warn("""
                Business Rule Violation
                URL    : {}
                Method : {}
                Status : {}
                Detail : {}
                """,
                request.getRequestURI(),
                request.getMethod(),
                status.value(),
                message);

        return buildGenericResponse(status, ErrorCode.BAD_REQUEST, message, request);
    }


    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request)
    {
        log.warn("Data integrity violation on {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMostSpecificCause().getMessage());

        return buildGenericResponse(HttpStatus.CONFLICT, ErrorCode.BAD_REQUEST, "The request conflicts with existing data or is missing a required value.", request);
    }


    /* The row was changed or deleted by someone else while this request was running. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleConcurrentChange(OptimisticLockingFailureException ex, HttpServletRequest request)
    {
        return buildGenericResponse(HttpStatus.CONFLICT, ErrorCode.BAD_REQUEST, "The record was changed or deleted by someone else. Reload and try again.", request);
    }


    /* ?sort= with a field that does not exist. */
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ErrorResponse> handleUnknownSortField(PropertyReferenceException ex, HttpServletRequest request)
    {
        return buildGenericResponse(HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST, "Unknown sort field : " + ex.getPropertyName(), request);
    }


    /* The transaction is rolled back, so PMS keeps its previous data when Keycloak fails. */
    @ExceptionHandler({WebApplicationException.class, ProcessingException.class})
    public ResponseEntity<ErrorResponse> handleLoginServerError(RuntimeException ex, HttpServletRequest request)
    {
        log.error("Keycloak call failed on {} {}", request.getMethod(), request.getRequestURI(), ex);

        return buildGenericResponse(HttpStatus.BAD_GATEWAY, ErrorCode.LOGIN_SERVER_ERROR, "The login server (Keycloak) could not complete the request. The change was not saved; please try again.", request);
    }


    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ErrorResponse> handleNotAcceptable(HttpMediaTypeNotAcceptableException ex, HttpServletRequest request)
    {
        return buildGenericResponse(HttpStatus.NOT_ACCEPTABLE, ErrorCode.BAD_REQUEST, "Only application/json responses are supported.", request);
    }


    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex, HttpServletRequest request)
    {
        return buildGenericResponse(HttpStatus.NOT_FOUND, ErrorCode.BAD_REQUEST, "Resource not found.", request);
    }


    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex, HttpServletRequest request)
    {
        return buildGenericResponse(HttpStatus.METHOD_NOT_ALLOWED, ErrorCode.BAD_REQUEST, "HTTP method " + ex.getMethod() + " is not supported for this endpoint.", request);
    }


    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex, HttpServletRequest request)
    {
        return buildGenericResponse(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ErrorCode.BAD_REQUEST, "Unsupported content type.", request);
    }


    /*
     * Denials raised by @PreAuthorize / @PostAuthorize method security are
     * thrown inside the DispatcherServlet, so they never reach the
     * CustomAccessDeniedHandler that only sits in the filter chain. Without the
     * handlers below they fall through to handleException and are reported as
     * 500 instead of 403.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request)
    {
        log.warn("""
                Authorization Denied
                URL    : {}
                Method : {}
                Detail : {}
                """,
                request.getRequestURI(),
                request.getMethod(),
                ex.getMessage());

        return buildGenericResponse(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, ex.getMessage(), request);
    }


    /*
     * The JWT was valid (the filter chain already authenticated the caller), but
     * no PMS user is linked to that Keycloak account. Returning 401 here would make
     * a frontend discard a perfectly valid token and loop back to the login page,
     * so this is reported as 403 with an explanatory message.
     */
    @ExceptionHandler(UsernameNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleUserNotProvisioned(UsernameNotFoundException ex, HttpServletRequest request)
    {
        log.warn("Authenticated account is not linked to a PMS user on {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());

        return buildGenericResponse(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, "Your account is not linked to an employee record in the Performance Tracker. Please contact HR.", request);
    }


    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex, HttpServletRequest request)
    {
        log.warn("""
                Authentication Failed
                URL    : {}
                Method : {}
                Detail : {}
                """,
                request.getRequestURI(),
                request.getMethod(),
                ex.getMessage());

        return buildGenericResponse(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, ex.getMessage(), request);
    }


    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception ex, HttpServletRequest request)
    {
        String traceId = generateTraceId();

        log.error("""
                Unexpected Exception
                Trace ID : {}
                URL      : {}
                Method   : {}
                """,
                traceId,
                request.getRequestURI(),
                request.getMethod(),
                ex);

        // Internal details (SQL, class names, stack messages) stay in the server log;
        // the client gets a generic message plus the trace ID to quote when reporting it.
        ErrorResponse response = ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .error(HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase())
                .errorCode(ErrorCode.INTERNAL_SERVER_ERROR.getCode())
                .message("An unexpected error occurred. Please contact support with trace ID " + traceId + ".")
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).contentType(MediaType.APPLICATION_JSON).body(response);
    }


    private ResponseEntity<ErrorResponse> buildErrorResponse(BaseException ex, HttpStatus status, HttpServletRequest request)
    {
        ErrorResponse response = ErrorResponse.builder()
                        .timestamp(LocalDateTime.now())
                        .status(status.value())
                        .error(status.getReasonPhrase())
                        .errorCode(ex.getErrorCode().getCode())
                        .message(ex.getMessage())
                        .path(request.getRequestURI())
                        .traceId(generateTraceId())
                        .build();

        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(response);
    }

    private ResponseEntity<ErrorResponse> buildGenericResponse(HttpStatus status, ErrorCode errorCode, String message, HttpServletRequest request)
    {
        ErrorResponse response = ErrorResponse.builder()
                        .timestamp(LocalDateTime.now())
                        .status(status.value())
                        .error(status.getReasonPhrase())
                        .errorCode(errorCode.getCode())
                        .message(message)
                        .path(request.getRequestURI())
                        .traceId(generateTraceId())
                        .build();

        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(response);
    }

    private HttpStatus resolveHttpStatus(BaseException ex)
    {
        return switch (ex.getErrorCode())
        {

            case DEPARTMENT_NOT_FOUND,
                 DESIGNATION_NOT_FOUND,
                 DEPARTMENT_DESIGNATION_NOT_FOUND,
                 EMPLOYEE_NOT_FOUND,
                 EMPLOYEE_PHOTO_NOT_FOUND,
                 USER_NOT_FOUND,
                 ROLE_NOT_FOUND,
                 KEYCLOAK_USER_NOT_FOUND,
                 KRA_NOT_FOUND,
                 KPA_NOT_FOUND,
                 KPI_NOT_FOUND,
                 PERFORMANCE_TEMPLATE_NOT_FOUND -> HttpStatus.NOT_FOUND;

            case DEPARTMENT_ALREADY_EXISTS,
                 DESIGNATION_ALREADY_EXISTS,
                 DEPARTMENT_DESIGNATION_ALREADY_EXISTS,
                 EMPLOYEE_ALREADY_EXISTS,
                 EMPLOYEE_CODE_ALREADY_EXISTS,
                 EMPLOYEE_EMAIL_ALREADY_EXISTS,
                 USER_ALREADY_EXISTS,
                 ROLE_ALREADY_EXISTS,
                 KRA_ALREADY_EXISTS,
                 KPA_ALREADY_EXISTS,
                 KPI_ALREADY_EXISTS,
                 PERFORMANCE_TEMPLATE_ALREADY_EXISTS,
                 RESOURCE_IN_USE -> HttpStatus.CONFLICT;

            case DEPARTMENT_ALREADY_ACTIVE,
                 DEPARTMENT_ALREADY_INACTIVE,
                 DESIGNATION_ALREADY_ACTIVE,
                 DESIGNATION_ALREADY_INACTIVE,
                 DEPARTMENT_DESIGNATION_ALREADY_ACTIVE,
                 DEPARTMENT_DESIGNATION_ALREADY_INACTIVE,
                 EMPLOYEE_ALREADY_ACTIVE,
                 EMPLOYEE_ALREADY_INACTIVE,
                 VALIDATION_FAILED,
                 BAD_REQUEST -> HttpStatus.BAD_REQUEST;

            case UNAUTHORIZED -> HttpStatus.UNAUTHORIZED;

            case FORBIDDEN -> HttpStatus.FORBIDDEN;

            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };

    }

    private String generateTraceId()
    {
        return UUID.randomUUID().toString();
    }

}
