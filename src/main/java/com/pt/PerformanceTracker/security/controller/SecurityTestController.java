package com.pt.PerformanceTracker.security.controller;

import com.pt.PerformanceTracker.security.service.CustomUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/security")
@RequiredArgsConstructor
public class SecurityTestController {

    private final CustomUserService customUserService;

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser()
    {

        String keycloakId = customUserService.getCurrentKeycloakId();
        String email = customUserService.getCurrentEmail();
        String firstName = customUserService.getCurrentFirstName();
        String lastName = customUserService.getCurrentLastName();

        log.debug("Current user: keycloakId={}, email={}", keycloakId, email);

        /*
         * Map.of(...) rejects null values, so a Keycloak user without a
         * family_name (single-name users) used   to  get HTTP 500 here.
         * LinkedHashMap keeps the same keys and order and allows nulls.
         */
        Map<String, String> body = new LinkedHashMap<>();
        body.put("keycloakId", String.valueOf(keycloakId));
        body.put("firstName", firstName);
           body.put("lastName", lastName);
        body.put("email", String.valueOf(email));

        return ResponseEntity.ok(body);
    }

    @GetMapping("/authorities")
    public ResponseEntity<?> getAuthorities() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        return ResponseEntity.ok(authentication.getAuthorities());
    }
}
