package com.pt.PerformanceTracker.organization.user.dto.responseDto;

import lombok.*;

import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserResponseDto {

    private Long id;

    private Long employeeId;

    private Long employeeCode;

    private String keycloakId;

    private String firstName;

    private String lastName;

    private String email;

    private Boolean enabled;

    private Set<UserRoleResponseDto> roles;
}