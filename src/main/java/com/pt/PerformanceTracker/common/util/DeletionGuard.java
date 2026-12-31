package com.pt.PerformanceTracker.common.util;

import com.pt.PerformanceTracker.common.exception.ResourceInUseException;

import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Refuses a permanent delete while other records still depend on the row, and says which ones. */
public final class DeletionGuard
{
    private DeletionGuard()
    {
    }

    /** @param usages label (e.g. "KPAs") to number of dependent rows, active and inactive */
    public static void requireUnused(String resource, Map<String, Long> usages)
    {
        requireUnused(resource, "deleted", usages);
    }

    public static void requireUnused(String resource, String action, Map<String, Long> usages)
    {
        String inUse = new TreeMap<>(usages).entrySet().stream()
                .filter(usage -> usage.getValue() > 0)
                .map(usage -> usage.getKey() + ": " + usage.getValue())
                .collect(Collectors.joining(", "));

        if (!inUse.isEmpty())
        {
            throw new ResourceInUseException(resource + " cannot be " + action + " because it is still in use (" + inUse
                    + "). Move or delete these records first; inactive ones count too.");
        }
    }
}
