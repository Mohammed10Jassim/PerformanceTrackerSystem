package com.pt.PerformanceTracker.organization.employee.photo;

import org.hibernate.type.descriptor.java.PrimitiveByteArrayJavaType;

/** Keeps image bytes out of the SQL parameter log, which the dev profile turns on. */
public class UnloggedBytesJavaType extends PrimitiveByteArrayJavaType
{
    @Override
    public String extractLoggableRepresentation(byte[] value)
    {
        return value == null ? "null" : "byte[" + value.length + "]";
    }
}
