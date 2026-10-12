package com.pt.PerformanceTracker.security.keycloak.dto;

import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KeycloakUserResponse {

    private String id;

    private String username;

    private String firstName;

    private String lastName;

    private String email;

    private Boolean enabled;

    private Boolean emailVerified;

    @Builder.Default
    private Set<String> roles = new HashSet<>();
}