package com.pt.PerformanceTracker.security.keycloak.serviceImpl;

import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.organization.employee.repository.EmployeeRepository;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.organization.user.repository.UserRepository;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserResponse;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserSyncResult;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserService;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class KeycloakUserSyncServiceImpl
        implements KeycloakUserSyncService {

    private final KeycloakUserService keycloakUserService;
    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;

    @Override
    @Transactional
    public KeycloakUserSyncResult syncUsers() {

        List<KeycloakUserResponse> keycloakUsers =
                keycloakUserService.findAllUsers();

        List<String> createdUsers = new ArrayList<>();
        List<String> updatedUsers = new ArrayList<>();
        List<String> skippedUsers = new ArrayList<>();
        List<String> failedUsers = new ArrayList<>();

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
                 * when the Keycloak user has no client roles.
                 */
                if (keycloakUser.getRoles() == null
                        || keycloakUser.getRoles().isEmpty()) {

                    keycloakUserService
                            .ensureEmployeeRole(
                                    keycloakUser.getId()
                            );

                    keycloakUser =
                            keycloakUserService
                                    .findUserById(
                                            keycloakUser.getId()
                                    );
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
                .createdUsers(createdUsers)
                .updatedUsers(updatedUsers)
                .skippedUsers(skippedUsers)
                .failedUsers(failedUsers)
                .build();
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