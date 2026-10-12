package com.pt.PerformanceTracker.security.keycloak.dto;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KeycloakUserSyncResult {

    private int total;
    private int created;
    private int updated;
    private int skipped;
    private int failed;

    @Builder.Default
    private List<String> createdUsers = new ArrayList<>();

    @Builder.Default
    private List<String> updatedUsers = new ArrayList<>();

    @Builder.Default
    private List<String> skippedUsers = new ArrayList<>();

    @Builder.Default
    private List<String> failedUsers = new ArrayList<>();
}