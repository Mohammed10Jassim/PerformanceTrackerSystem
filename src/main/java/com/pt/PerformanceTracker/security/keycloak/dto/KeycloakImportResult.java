package com.pt.PerformanceTracker.security.keycloak.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Builder
public class KeycloakImportResult
{

    private int total;

    private int created;

    private int skipped;

    private int failed;

    @Builder.Default
    private List<String> createdUsers = new ArrayList<>();

    @Builder.Default
    private List<String> skippedUsers = new ArrayList<>();

    @Builder.Default
    private List<String> failedUsers = new ArrayList<>();
}