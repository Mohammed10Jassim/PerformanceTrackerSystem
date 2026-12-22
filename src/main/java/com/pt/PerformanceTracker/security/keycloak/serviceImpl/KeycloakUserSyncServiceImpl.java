package com.pt.PerformanceTracker.security.keycloak.serviceImpl;

import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.organization.employee.repository.EmployeeRepository;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.organization.user.repository.UserRepository;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserResponse;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserSyncResult;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserService;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserSyncService;
import com.pt.PerformanceTracker.security.role.entity.RoleEntity;
import com.pt.PerformanceTracker.security.role.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class KeycloakUserSyncServiceImpl
        implements KeycloakUserSyncService {

    private final KeycloakUserService keycloakUserService;
    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final RoleRepository roleRepository;

    @Override
    @Transactional
    public KeycloakUserSyncResult syncUsers() {

        List<KeycloakUserResponse> keycloakUsers =
                keycloakUserService.findAllUsers();

        List<String> createdUsers = new ArrayList<>();
        List<String> updatedUsers = new ArrayList<>();
        List<String> skippedUsers = new ArrayList<>();
        List<String> failedUsers = new ArrayList<>();
        List<String> roleChanges = new ArrayList<>();
        List<String> rolesOnlyInPms = new ArrayList<>();
        Set<String> unknownRoles = new TreeSet<>();
        int rolesAdded = 0;

        Map<String, RoleEntity> pmsRoles = roleRepository.findAll().stream()
                .collect(Collectors.toMap(RoleEntity::getName, Function.identity()));

        for (KeycloakUserResponse keycloakUser : keycloakUsers) {

            String email =
                    normalizeEmail(keycloakUser.getEmail());

            try {

                if (email == null) {

                    skippedUsers.add(
                            "Keycloak ID "
                                    + keycloakUser.getId()
                                    + " -> Email is missing"
                    );

                    continue;
                }

                /*
                 * 1. Find existing PMS user by Keycloak ID.
                 */
                Optional<UserEntity> existingByKeycloakId =
                        userRepository.findByKeycloakId(
                                keycloakUser.getId()
                        );

                if (existingByKeycloakId.isPresent()) {

                    // Read the roles first: if Keycloak fails, the user stays untouched.
                    Set<String> keycloakRoles = keycloakUserService
                            .getEffectiveClientRoles(keycloakUser.getId());

                    rolesAdded += addMissingRoles(
                            existingByKeycloakId.get(), email, keycloakRoles,
                            pmsRoles, roleChanges, rolesOnlyInPms, unknownRoles
                    );

                    updateExistingUser(
                            existingByKeycloakId.get(),
                            keycloakUser
                    );

                    updatedUsers.add(
                            email
                                    + " -> userId="
                                    + existingByKeycloakId
                                    .get()
                                    .getId()
                    );

                    continue;
                }

                /*
                 * 2. Keycloak ID is not linked.
                 *
                 * Try email matching.
                 */
                Optional<UserEntity> existingByEmail =
                        userRepository.findByEmailIgnoreCase(email);

                if (existingByEmail.isPresent()) {

                    UserEntity user =
                            existingByEmail.get();

                    Set<String> keycloakRoles = keycloakUserService
                            .getEffectiveClientRoles(keycloakUser.getId());

                    rolesAdded += addMissingRoles(
                            user, email, keycloakRoles,
                            pmsRoles, roleChanges, rolesOnlyInPms, unknownRoles
                    );

                    updateExistingUser(
                            user,
                            keycloakUser
                    );

                    updatedUsers.add(
                            email
                                    + " -> userId="
                                    + user.getId()
                    );

                    continue;
                }

                /*
                 * 3. No PMS UserEntity exists.
                 *
                 * Find the Employee.
                 */
                Optional<EmployeeEntity> employeeOptional =
                        employeeRepository
                                .findByEmailIgnoreCase(email);

                if (employeeOptional.isEmpty()) {

                    skippedUsers.add(
                            email
                                    + " -> Employee not found"
                    );

                    continue;
                }

                EmployeeEntity employee =
                        employeeOptional.get();

                /*
                 * 4. New Keycloak user + matching Employee.
                 *
                 * Ensure the default EMPLOYEE role exists
                 * when the Keycloak user has no client roles,
                 * not even through a group or the default roles.
                 */
                Set<String> keycloakRoles = keycloakUserService
                        .getEffectiveClientRoles(keycloakUser.getId());

                if (keycloakRoles.isEmpty()) {

                    keycloakUserService
                            .ensureEmployeeRole(
                                    keycloakUser.getId()
                            );

                    keycloakRoles = keycloakUserService
                            .getEffectiveClientRoles(keycloakUser.getId());
                }

                /*
                 * 5. Create PMS UserEntity.
                 */
                UserEntity newUser =
                        UserEntity.builder()
                                .employee(employee)
                                .firstName(employee.getFirstName())
                                .lastName(employee.getLastName())
                                .keycloakId(keycloakUser.getId())
                                .email(email)
                                .enabled(
                                        Boolean.TRUE.equals(
                                                keycloakUser.getEnabled()
                                        )
                                )
                                .build();

                rolesAdded += addMissingRoles(
                        newUser, email, keycloakRoles,
                        pmsRoles, roleChanges, rolesOnlyInPms, unknownRoles
                );

                UserEntity savedUser =
                        userRepository.save(newUser);

                createdUsers.add(
                        email
                                + " -> userId="
                                + savedUser.getId()
                );

            } catch (Exception exception) {

                failedUsers.add(
                        email
                                + " -> "
                                + exception.getMessage()
                );
            }
        }

        return KeycloakUserSyncResult.builder()
                .total(keycloakUsers.size())
                .created(createdUsers.size())
                .updated(updatedUsers.size())
                .skipped(skippedUsers.size())
                .failed(failedUsers.size())
                .rolesAdded(rolesAdded)
                .createdUsers(createdUsers)
                .updatedUsers(updatedUsers)
                .skippedUsers(skippedUsers)
                .failedUsers(failedUsers)
                .roleChanges(roleChanges)
                .rolesOnlyInPms(rolesOnlyInPms)
                .unknownRoles(new ArrayList<>(unknownRoles))
                .build();
    }

    /**
     * Adds the Keycloak roles the PMS user does not have yet. Never removes a role:
     * roles that only exist in PMS are reported so an administrator can decide.
     *
     * @return number of roles added
     */
    private int addMissingRoles(
            UserEntity user,
            String email,
            Set<String> keycloakRoles,
            Map<String, RoleEntity> pmsRoles,
            List<String> roleChanges,
            List<String> rolesOnlyInPms,
            Set<String> unknownRoles
    ) {

        Set<String> currentRoles = user.getRoles().stream()
                .map(RoleEntity::getName)
                .collect(Collectors.toSet());

        Set<String> added = new TreeSet<>();

        for (String roleName : keycloakRoles) {

            RoleEntity role = pmsRoles.get(roleName);

            if (role == null) {
                unknownRoles.add(roleName);
            } else if (!currentRoles.contains(roleName)) {
                user.getRoles().add(role);
                added.add(roleName);
            }
        }

        if (!added.isEmpty()) {
            roleChanges.add(email + " -> added " + String.join(", ", added));
        }

        Set<String> extra = new TreeSet<>(currentRoles);
        extra.removeAll(keycloakRoles);

        if (!extra.isEmpty()) {
            rolesOnlyInPms.add(email + " -> " + String.join(", ", extra));
        }

        return added.size();
    }

    private void updateExistingUser(
            UserEntity user,
            KeycloakUserResponse keycloakUser
    ) {

        String email =
                normalizeEmail(keycloakUser.getEmail());

        user.setKeycloakId(keycloakUser.getId());
        user.setEmail(email);

        user.setEnabled(
                Boolean.TRUE.equals(
                        keycloakUser.getEnabled()
                )
        );

        if (user.getEmployee() != null) {

            user.setFirstName(
                    user.getEmployee().getFirstName()
            );

            user.setLastName(
                    user.getEmployee().getLastName()
            );
        }

        userRepository.save(user);
    }

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {
            return null;
        }

        return email
                .trim()
                .toLowerCase(Locale.ROOT);
    }
}