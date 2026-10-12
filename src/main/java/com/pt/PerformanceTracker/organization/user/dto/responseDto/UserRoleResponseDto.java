package com.pt.PerformanceTracker.organization.user.dto.responseDto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class UserRoleResponseDto
{

    private Long id;

    private String name;
}