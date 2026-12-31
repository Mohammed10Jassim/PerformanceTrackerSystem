package com.pt.PerformanceTracker.organization.employee.dto.requestDto;

/** Phone rule shared by all employee requests: 7 to 15 digits with an optional leading +, or empty to clear. */
final class PhoneFormat
{
    static final String REGEX = "^(\\+?[0-9]{7,15})?$";
    static final String MESSAGE = "Phone must be 7 to 15 digits, with an optional leading +.";

    private PhoneFormat()
    {
    }
}
