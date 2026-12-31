package com.pt.PerformanceTracker.common.exception;

import com.pt.PerformanceTracker.common.exception.code.ErrorCode;
import lombok.Getter;

/** One wrong field. The message is shown both as the general message and next to the field. */
@Getter
public class InvalidFieldException extends BaseException
{
    private final String field;

    public InvalidFieldException(String field, String message)
    {
        super(ErrorCode.VALIDATION_FAILED, message);
        this.field = field;
    }
}
