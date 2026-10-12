package com.pt.PerformanceTracker.security.keycloak.controller;

import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserResponse;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserSyncResult;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserUpdateResult;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserVerificationResult;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserService;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserSyncService;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserVerificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@PreAuthorize("hasAnyRole('ADMIN','HR_ADMIN')")
@RestController
@RequestMapping("/keycloak")
@RequiredArgsConstructor
public class KeycloakUserController {

    private final KeycloakUserService keycloakUserService;
    private final KeycloakUserSyncService keycloakUserSyncService;
    private final KeycloakUserVerificationService keycloakUserVerificationService;

    @GetMapping("/users")
    public List<KeycloakUserResponse> getAllKeycloakUsers() {

        return keycloakUserService.findAllUsers();
    }

    @PostMapping("/sync-users")
    public KeycloakUserSyncResult syncUsers() {

        return keycloakUserSyncService.syncUsers();
    }

    @GetMapping("/verify-users")
    public KeycloakUserVerificationResult verifyUsers() {
        return keycloakUserVerificationService.verifyUsers();
    }
}