package com.pt.PerformanceTracker.security.keycloak.serviceImpl;

import com.pt.PerformanceTracker.security.keycloak.config.KeycloakAdminProperties;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserResponse;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserUpdateResult;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.ClientResource;
import org.keycloak.admin.client.resource.UsersResource;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class KeycloakUserServiceImpl implements KeycloakUserService {

    private static final int PAGE_SIZE = 100;

    private static final String PERFORMANCE_TRACKER_CLIENT =
            "performance-tracker";

    private static final String DEFAULT_ROLE = "EMPLOYEE";

    private final Keycloak keycloak;
    private final KeycloakAdminProperties properties;

    /*
     * Cached Keycloak internal client UUID.
     * This is different from the client ID "performance-tracker".
     */
    private volatile String cachedClientInternalId;

    @Override
    public KeycloakUserResponse findUserByUsername(String username) {

        if (username == null || username.isBlank()) {
            return null;
        }

        List<UserRepresentation> users = getUsersResource()
                .searchByUsername(username.trim(), true);

        if (users.isEmpty()) {
            return null;
        }

        return toResponse(users.get(0));
    }

    @Override
    public KeycloakUserResponse findUserByEmail(String email) {

        if (email == null || email.isBlank()) {
            return null;
        }

        List<UserRepresentation> users = getUsersResource()
                .searchByEmail(email.trim(), true);

        if (users.isEmpty()) {
            return null;
        }

        return toResponse(users.get(0));
    }

    @Override
    public KeycloakUserResponse findUserById(String userId) {

        if (userId == null || userId.isBlank()) {
            return null;
        }

        UserRepresentation user = getUsersResource()
                .get(userId)
                .toRepresentation();

        return toResponse(user);
    }

    @Override
    public List<KeycloakUserResponse> findAllUsers() {

        List<KeycloakUserResponse> users = new ArrayList<>();
        UsersResource usersResource = getUsersResource();

        /*
         * Resolve client-role membership once per role (a handful of calls)
         * instead of one role-mapping call per user. Falls back to the
         * per-user lookup if the membership query is not permitted.
         */
        Map<String, Set<String>> rolesByUserId = loadClientRoleMembership();

        int first = 0;

        while (true) {
            List<UserRepresentation> page =
                    usersResource.list(first, PAGE_SIZE);

            if (page == null || page.isEmpty()) {
                break;
            }

            for (UserRepresentation user : page) {
                if (rolesByUserId != null) {
                    users.add(toResponse(
                            user,
                            new HashSet<>(rolesByUserId.getOrDefault(user.getId(), Set.of()))
                    ));
                } else {
                    users.add(toResponse(user));
                }
            }

            if (page.size() < PAGE_SIZE) {
                break;
            }

            first += PAGE_SIZE;
        }

        return users;
    }

    @Override
    public void updateUser(
            String userId,
            Set<String> roles,
            boolean enabled
    ) {
        updateUserEnabled(userId, enabled);
        updateUserRoles(userId, roles);
    }

    @Override
    public void updateUserEnabled(String userId, boolean enabled) {

        validateUserId(userId);

        UserRepresentation user = getUsersResource()
                .get(userId)
                .toRepresentation();

        user.setEnabled(enabled);

        getUsersResource()
                .get(userId)
                .update(user);
    }

    @Override
    public void updateUserRoles(
            String userId,
            Set<String> roles
    ) {
        validateUserId(userId);

        Set<String> requestedRoles = roles == null
                ? new HashSet<>()
                : roles.stream()
                  .filter(role -> role != null && !role.isBlank())
                  .map(String::trim)
                  .collect(Collectors.toCollection(HashSet::new));

        if (requestedRoles.isEmpty()) {
            requestedRoles.add(DEFAULT_ROLE);
        }

        ClientResource clientResource = getClientResource();
        String clientInternalId = getClientInternalId();

        // Validate every requested role before modifying assignments.
        List<RoleRepresentation> newRoles = requestedRoles.stream()
                .map(roleName -> {
                    try {
                        return clientResource.roles()
                                .get(roleName)
                                .toRepresentation();
                    } catch (Exception exception) {
                        throw new IllegalArgumentException(
                                "Keycloak client role not found: " + roleName,
                                exception
                        );
                    }
                })
                .toList();

        var roleMapping = getUsersResource()
                .get(userId)
                .roles();

        List<RoleRepresentation> existingRoles = roleMapping
                .clientLevel(clientInternalId)
                .listAll();

        if (existingRoles != null && !existingRoles.isEmpty()) {
            roleMapping.clientLevel(clientInternalId)
                    .remove(existingRoles);
        }

        roleMapping.clientLevel(clientInternalId)
                .add(newRoles);
    }

    @Override
    public void ensureEmployeeRole(String userId) {

        validateUserId(userId);

        Set<String> existingRoles = getClientRoles(userId);

        if (!existingRoles.isEmpty()) {
            log.debug(
                    "User {} already has client roles {}; preserving them",
                    userId,
                    existingRoles
            );
            return;
        }

        RoleRepresentation employeeRole = getClientResource()
                .roles()
                .get(DEFAULT_ROLE)
                .toRepresentation();

        getUsersResource()
                .get(userId)
                .roles()
                .clientLevel(getClientInternalId())
                .add(List.of(employeeRole));

        log.info("Assigned default EMPLOYEE role to Keycloak user {}", userId);
    }

    @Override
    public Set<String> getEffectiveClientRoles(String userId) {

        validateUserId(userId);

        return getUsersResource()
                .get(userId)
                .roles()
                .clientLevel(getClientInternalId())
                .listEffective()
                .stream()
                .map(RoleRepresentation::getName)
                .collect(Collectors.toSet());
    }

    private Set<String> getClientRoles(String userId) {

        return getUsersResource()
                .get(userId)
                .roles()
                .clientLevel(getClientInternalId())
                .listAll()
                .stream()
                .map(RoleRepresentation::getName)
                .collect(Collectors.toSet());
    }

    private ClientResource getClientResource() {

        String targetRealm = properties.getTargetRealm();
        String clientId = PERFORMANCE_TRACKER_CLIENT;

        // The internal ID does not change, so look it up only once.
        String knownInternalId = cachedClientInternalId;
        if (knownInternalId != null) {
            return keycloak.realm(targetRealm)
                    .clients()
                    .get(knownInternalId);
        }

        List<ClientRepresentation> clients = keycloak
                .realm(targetRealm)
                .clients()
                .findByClientId(clientId);

        if (clients == null || clients.isEmpty()) {
            throw new IllegalStateException(
                    "Keycloak client '" + clientId
                            + "' not found in realm '" + targetRealm + "'"
            );
        }

        String internalId = clients.get(0).getId();

        if (internalId == null || internalId.isBlank()) {
            throw new IllegalStateException(
                    "Keycloak returned no internal ID for client '"
                            + clientId + "' in realm '" + targetRealm + "'"
            );
        }

        cachedClientInternalId = internalId;

        return keycloak.realm(targetRealm)
                .clients()
                .get(internalId);
    }

    private String getClientInternalId() {

        String internalId = cachedClientInternalId;

        if (internalId != null) {
            return internalId;
        }

        synchronized (this) {
            if (cachedClientInternalId != null) {
                return cachedClientInternalId;
            }

            String targetRealm = properties.getTargetRealm();

            log.info(
                    "Looking up Keycloak client '{}' in target realm '{}'",
                    PERFORMANCE_TRACKER_CLIENT,
                    targetRealm
            );

            List<ClientRepresentation> clients = keycloak
                    .realm(targetRealm)
                    .clients()
                    .findByClientId(PERFORMANCE_TRACKER_CLIENT);

            if (clients == null || clients.isEmpty()) {
                log.error(
                        "No Keycloak client '{}' found in target realm '{}'",
                        PERFORMANCE_TRACKER_CLIENT,
                        targetRealm
                );

                throw new IllegalStateException(
                        "Keycloak client not found: "
                                + PERFORMANCE_TRACKER_CLIENT
                                + " in realm: " + targetRealm
                );
            }

            cachedClientInternalId = clients.get(0).getId();

            if (cachedClientInternalId == null
                    || cachedClientInternalId.isBlank()) {
                cachedClientInternalId = null;

                throw new IllegalStateException(
                        "Keycloak returned an empty internal client ID for "
                                + PERFORMANCE_TRACKER_CLIENT
                );
            }

            log.info(
                    "Resolved Keycloak client '{}' to internal ID '{}'",
                    PERFORMANCE_TRACKER_CLIENT,
                    cachedClientInternalId
            );

            return cachedClientInternalId;
        }
    }

    private UsersResource getUsersResource() {
        return keycloak
                .realm(properties.getTargetRealm())
                .users();
    }

    /**
     * Returns userId -> directly assigned performance-tracker client roles,
     * or null when the membership could not be read (caller falls back).
     * Uses direct role mappings, the same data clientLevel(...).listAll() returns.
     */
    private Map<String, Set<String>> loadClientRoleMembership() {

        try {
            ClientResource clientResource = getClientResource();
            Map<String, Set<String>> rolesByUserId = new HashMap<>();

            for (RoleRepresentation role : clientResource.roles().list()) {

                int first = 0;

                while (true) {
                    List<UserRepresentation> members = clientResource.roles()
                            .get(role.getName())
                            .getUserMembers(first, PAGE_SIZE);

                    if (members == null || members.isEmpty()) {
                        break;
                    }

                    for (UserRepresentation member : members) {
                        rolesByUserId
                                .computeIfAbsent(member.getId(), id -> new HashSet<>())
                                .add(role.getName());
                    }

                    if (members.size() < PAGE_SIZE) {
                        break;
                    }

                    first += PAGE_SIZE;
                }
            }

            return rolesByUserId;

        } catch (RuntimeException exception) {
            log.warn("Could not load client role membership in bulk; falling back to per-user lookup: {}",
                    exception.getMessage());
            return null;
        }
    }

    private KeycloakUserResponse toResponse(UserRepresentation user) {
        return toResponse(user, getClientRoles(user.getId()));
    }

    private KeycloakUserResponse toResponse(UserRepresentation user, Set<String> roles) {

        return KeycloakUserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .enabled(user.isEnabled())
                .emailVerified(user.isEmailVerified())
                .roles(roles)
                .build();
    }

    private void validateUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException(
                    "Keycloak user ID must not be blank"
            );
        }
    }
}
