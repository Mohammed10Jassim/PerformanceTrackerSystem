
package com.pt.PerformanceTracker.security.keycloak.serviceImpl;

import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.organization.user.repository.UserRepository;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserResponse;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserVerificationResult;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserService;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserVerificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class KeycloakUserVerificationServiceImpl
        implements KeycloakUserVerificationService {

    private final UserRepository userRepository;
    private final KeycloakUserService keycloakUserService;

    @Override
    @Transactional(readOnly = true)
    public KeycloakUserVerificationResult verifyUsers() {

        List<UserEntity> pmsUsers = userRepository.findAll();

        // Read accounts from Keycloak. No Keycloak records are modified.
        List<KeycloakUserResponse> keycloakUsers =
                keycloakUserService.findAllUsers();

        Map<String, KeycloakUserResponse> keycloakById =
                new HashMap<>();

        Map<String, KeycloakUserResponse> keycloakByEmail =
                new HashMap<>();

        for (KeycloakUserResponse keycloakUser : keycloakUsers) {

            String id = normalizeId(keycloakUser.getId());
            String email = normalizeEmail(keycloakUser.getEmail());

            if (id != null) {
                keycloakById.putIfAbsent(id, keycloakUser);
            }

            if (email != null) {
                keycloakByEmail.putIfAbsent(email, keycloakUser);
            }
        }

        KeycloakUserVerificationResult result =
                KeycloakUserVerificationResult.builder()
                        .pmsUsersChecked(pmsUsers.size())
                        .missingUsers(new ArrayList<>())
                        .emailMismatchUsers(new ArrayList<>())
                        .employeeLinkErrorsDetails(new ArrayList<>())
                        .keycloakIdMismatchUsers(new ArrayList<>())
                        .keycloakAccountsWithoutPmsUserDetails(
                                new ArrayList<>()
                        )
                        .build();

        // IDs of Keycloak accounts successfully matched by stored ID.
        Set<String> matchedKeycloakIds = new HashSet<>();

        for (UserEntity pmsUser : pmsUsers) {

            String pmsId = normalizeId(pmsUser.getKeycloakId());
            String pmsEmail = normalizeEmail(pmsUser.getEmail());

            boolean employeeLinkValid = pmsUser.getEmployee() != null;

            if (!employeeLinkValid) {
                result.getEmployeeLinkErrorsDetails().add(
                        describe(pmsUser)
                                + " -> Employee link is missing"
                );
            }

            if (pmsId == null) {
                result.getMissingUsers().add(
                        describe(pmsUser)
                                + " -> Keycloak ID is empty"
                );
                continue;
            }

            KeycloakUserResponse keycloakUser =
                    keycloakById.get(pmsId);

            if (keycloakUser == null) {

                result.getMissingUsers().add(
                        describe(pmsUser)
                                + " -> Keycloak ID not found: " + pmsId
                );

                // Diagnose whether the same email exists under another ID.
                KeycloakUserResponse emailMatch =
                        pmsEmail == null
                                ? null
                                : keycloakByEmail.get(pmsEmail);

                if (emailMatch != null) {
                    result.getKeycloakIdMismatchUsers().add(
                            describe(pmsUser)
                                    + " -> Stored Keycloak ID=" + pmsId
                                    + ", Keycloak ID for email="
                                    + emailMatch.getId()
                    );
                }

                continue;
            }

            String actualKeycloakId =
                    normalizeId(keycloakUser.getId());

            if (actualKeycloakId != null) {
                matchedKeycloakIds.add(actualKeycloakId);
            }

            String keycloakEmail =
                    normalizeEmail(keycloakUser.getEmail());

            boolean emailMatches =
                    pmsEmail != null && pmsEmail.equals(keycloakEmail);

            if (!emailMatches) {
                result.getEmailMismatchUsers().add(
                        describe(pmsUser)
                                + " -> PMS email=" + pmsUser.getEmail()
                                + ", Keycloak email="
                                + keycloakUser.getEmail()
                );
            }

            if (employeeLinkValid && emailMatches) {
                result.setMatched(result.getMatched() + 1);
            }
        }

        result.setMissingInKeycloak(
                result.getMissingUsers().size()
        );

        result.setEmailMismatches(
                result.getEmailMismatchUsers().size()
        );

        result.setEmployeeLinkErrors(
                result.getEmployeeLinkErrorsDetails().size()
        );

        // Report Keycloak accounts not matched to a PMS user by ID.
        // This is informational only: no account is created or deleted.
        for (KeycloakUserResponse keycloakUser : keycloakUsers) {

            String keycloakId = normalizeId(keycloakUser.getId());

            if (keycloakId != null
                    && !matchedKeycloakIds.contains(keycloakId)) {

                result.getKeycloakAccountsWithoutPmsUserDetails().add(
                        "Email=" + keycloakUser.getEmail()
                                + ", Keycloak ID=" + keycloakId
                );
            }
        }

        result.setKeycloakAccountsWithoutPmsUser(
                result.getKeycloakAccountsWithoutPmsUserDetails().size()
        );

        return result;
    }

    private String normalizeId(String id) {
        return id == null || id.isBlank()
                ? null
                : id.trim();
    }

    private String normalizeEmail(String email) {
        return email == null || email.isBlank()
                ? null
                : email.trim().toLowerCase(Locale.ROOT);
    }

    private String describe(UserEntity user) {
        return "PMS user ID=" + user.getId()
                + ", email=" + user.getEmail();
    }
}
