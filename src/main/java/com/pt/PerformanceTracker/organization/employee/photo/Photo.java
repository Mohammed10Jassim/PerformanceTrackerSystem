package com.pt.PerformanceTracker.organization.employee.photo;

/** An image that is safe to store: contentType is detected from the bytes and the metadata is removed. */
public record Photo(String contentType, byte[] data)
{
    @Override
    public String toString()
    {
        return "Photo[" + contentType + ", " + data.length + " bytes]";
    }
}
