package com.pt.PerformanceTracker.organization.user.dto.requestDto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateUserRequestDto {

    @NotEmpty(message = "At least one role is required")
    private Set<Long> roleIds;

    @NotNull(message = "Enabled status is required")
    private Boolean enabled;
}