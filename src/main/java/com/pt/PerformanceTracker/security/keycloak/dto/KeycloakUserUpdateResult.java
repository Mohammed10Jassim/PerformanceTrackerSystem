package com.pt.PerformanceTracker.security.keycloak.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KeycloakUserUpdateResult {

    private int total;
    private int updated;
    private int alreadyValid;
}