package com.pt.PerformanceTracker.common.exception.response;

import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
@SuperBuilder
public class ErrorResponse
{
    private LocalDateTime timestamp;
    private Integer status;
    private String error;
    private String errorCode;
    private String message;
    private String path;
    private String traceId;
}
