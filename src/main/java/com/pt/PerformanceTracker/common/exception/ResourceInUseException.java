package com.pt.PerformanceTracker.common.exception;

import com.pt.PerformanceTracker.common.exception.code.ErrorCode;

public class ResourceInUseException extends BaseException {

    public ResourceInUseException(String message)
    {
        super(ErrorCode.RESOURCE_IN_USE, message);
    }

}
