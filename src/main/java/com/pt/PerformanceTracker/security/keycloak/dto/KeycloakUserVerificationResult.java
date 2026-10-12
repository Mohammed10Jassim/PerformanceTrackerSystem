
package com.pt.PerformanceTracker.security.keycloak.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KeycloakUserVerificationResult {

    private int pmsUsersChecked;
    private int matched;
    private int missingInKeycloak;
    private int emailMismatches;
    private int employeeLinkErrors;
    private int keycloakAccountsWithoutPmsUser;

    @Builder.Default
    private List<String> missingUsers = new ArrayList<>();

    @Builder.Default
    private List<String> emailMismatchUsers = new ArrayList<>();

    @Builder.Default
    private List<String> employeeLinkErrorsDetails = new ArrayList<>();

    @Builder.Default
    private List<String> keycloakIdMismatchUsers = new ArrayList<>();

    @Builder.Default
    private List<String> keycloakAccountsWithoutPmsUserDetails =
            new ArrayList<>();
}
