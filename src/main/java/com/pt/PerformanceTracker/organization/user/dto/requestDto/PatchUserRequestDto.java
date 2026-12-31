package com.pt.PerformanceTracker.organization.user.dto.requestDto;

import jakarta.validation.constraints.Size;

import java.util.Set;

/** Partial update: a null field is left unchanged, in PMS and in Keycloak. */
public record PatchUserRequestDto(

        @Size(min = 1, message = "At least one role is required")
        Set<Long> roleIds,

        Boolean enabled
) {
}
