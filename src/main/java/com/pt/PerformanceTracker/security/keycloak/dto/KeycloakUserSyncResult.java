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

    /** Number of user_roles rows added by this sync. */
    private int rolesAdded;

    @Builder.Default
    private List<String> createdUsers = new ArrayList<>();

    @Builder.Default
    private List<String> updatedUsers = new ArrayList<>();

    @Builder.Default
    private List<String> skippedUsers = new ArrayList<>();

    @Builder.Default
    private List<String> failedUsers = new ArrayList<>();

    /** Roles copied from Keycloak to PMS, per user. */
    @Builder.Default
    private List<String> roleChanges = new ArrayList<>();

    /** Roles stored in PMS that Keycloak does not grant. Reported, never removed. */
    @Builder.Default
    private List<String> rolesOnlyInPms = new ArrayList<>();

    /** Keycloak client roles with no row in the PMS roles table. Skipped. */
    @Builder.Default
    private List<String> unknownRoles = new ArrayList<>();
}