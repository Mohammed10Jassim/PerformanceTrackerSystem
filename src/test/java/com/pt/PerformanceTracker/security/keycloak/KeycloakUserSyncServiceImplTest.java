package com.pt.PerformanceTracker.security.keycloak;

import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.organization.employee.repository.EmployeeRepository;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.organization.user.repository.UserRepository;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserResponse;
import com.pt.PerformanceTracker.security.keycloak.dto.KeycloakUserSyncResult;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserService;
import com.pt.PerformanceTracker.security.keycloak.serviceImpl.KeycloakUserSyncServiceImpl;
import com.pt.PerformanceTracker.security.role.entity.RoleEntity;
import com.pt.PerformanceTracker.security.role.repository.RoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KeycloakUserSyncServiceImplTest {

    private static final String ID = "kc-1";
    private static final String EMAIL = "a@x.test";

    private static final RoleEntity ADMIN = role("ADMIN");
    private static final RoleEntity MANAGER = role("MANAGER");
    private static final RoleEntity EMPLOYEE = role("EMPLOYEE");

    @Mock private KeycloakUserService keycloakUserService;
    @Mock private UserRepository userRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private RoleRepository roleRepository;
    @InjectMocks private KeycloakUserSyncServiceImpl service;

    @BeforeEach
    void setUp() {
        when(roleRepository.findAll()).thenReturn(List.of(ADMIN, MANAGER, EMPLOYEE));
        // findAllUsers only knows direct roles, so it reports none for a default role.
        when(keycloakUserService.findAllUsers()).thenReturn(List.of(
                KeycloakUserResponse.builder().id(ID).email(EMAIL).enabled(true).build()));
    }

    @Test
    void addsMissingEffectiveRoleAndKeepsExistingOnes() {
        UserEntity user = linkedUser(MANAGER);
        when(keycloakUserService.getEffectiveClientRoles(ID)).thenReturn(Set.of("MANAGER", "EMPLOYEE"));

        KeycloakUserSyncResult result = service.syncUsers();

        assertThat(names(user)).containsExactlyInAnyOrder("MANAGER", "EMPLOYEE");
        assertThat(result.getRolesAdded()).isEqualTo(1);
        assertThat(result.getRoleChanges()).containsExactly(EMAIL + " -> added EMPLOYEE");
        assertThat(result.getRolesOnlyInPms()).isEmpty();
    }

    @Test
    void secondRunAddsNothing() {
        linkedUser();
        when(keycloakUserService.getEffectiveClientRoles(ID)).thenReturn(Set.of("EMPLOYEE"));

        assertThat(service.syncUsers().getRolesAdded()).isEqualTo(1);

        KeycloakUserSyncResult second = service.syncUsers();
        assertThat(second.getRolesAdded()).isZero();
        assertThat(second.getRoleChanges()).isEmpty();
    }

    @Test
    void reportsButNeverRemovesRolesOnlyInPms() {
        UserEntity user = linkedUser(ADMIN, EMPLOYEE);
        when(keycloakUserService.getEffectiveClientRoles(ID)).thenReturn(Set.of("EMPLOYEE"));

        KeycloakUserSyncResult result = service.syncUsers();

        assertThat(names(user)).containsExactlyInAnyOrder("ADMIN", "EMPLOYEE");
        assertThat(result.getRolesOnlyInPms()).containsExactly(EMAIL + " -> ADMIN");
    }

    @Test
    void failedRoleLookupLeavesTheUserUntouched() {
        UserEntity user = linkedUser(ADMIN);
        user.setEnabled(false);
        when(keycloakUserService.getEffectiveClientRoles(ID)).thenThrow(new RuntimeException("HTTP 403 Forbidden"));

        KeycloakUserSyncResult result = service.syncUsers();

        assertThat(names(user)).containsExactly("ADMIN");
        assertThat(user.getEnabled()).isFalse();
        assertThat(result.getFailedUsers()).containsExactly(EMAIL + " -> HTTP 403 Forbidden");
        assertThat(result.getRolesOnlyInPms()).isEmpty();
        verify(userRepository, never()).save(any());
    }

    @Test
    void skipsAndReportsRolesMissingInPms() {
        UserEntity user = linkedUser();
        when(keycloakUserService.getEffectiveClientRoles(ID)).thenReturn(Set.of("EMPLOYEE", "AUDITOR"));

        KeycloakUserSyncResult result = service.syncUsers();

        assertThat(names(user)).containsExactly("EMPLOYEE");
        assertThat(result.getUnknownRoles()).containsExactly("AUDITOR");
    }

    @Test
    void addsRolesToAUserMatchedByEmail() {
        UserEntity user = user();
        user.setKeycloakId("old-id");
        when(userRepository.findByKeycloakId(ID)).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
        when(keycloakUserService.getEffectiveClientRoles(ID)).thenReturn(Set.of("EMPLOYEE"));

        service.syncUsers();

        assertThat(names(user)).containsExactly("EMPLOYEE");
        assertThat(user.getKeycloakId()).isEqualTo(ID);
    }

    @Test
    void createsNewUserWithTheDefaultRoleWithoutAssigningItDirectly() {
        newEmployee();
        when(keycloakUserService.getEffectiveClientRoles(ID)).thenReturn(Set.of("EMPLOYEE"));

        KeycloakUserSyncResult result = service.syncUsers();

        assertThat(names(savedUser())).containsExactly("EMPLOYEE");
        assertThat(result.getCreated()).isEqualTo(1);
        verify(keycloakUserService, never()).ensureEmployeeRole(anyString());
    }

    @Test
    void assignsEmployeeToANewUserWithoutAnyRole() {
        newEmployee();
        when(keycloakUserService.getEffectiveClientRoles(ID)).thenReturn(Set.of(), Set.of("EMPLOYEE"));

        service.syncUsers();

        verify(keycloakUserService).ensureEmployeeRole(ID);
        assertThat(names(savedUser())).containsExactly("EMPLOYEE");
    }

    private void newEmployee() {
        when(userRepository.findByKeycloakId(ID)).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());
        when(employeeRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(new EmployeeEntity()));
        when(userRepository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private UserEntity savedUser() {
        ArgumentCaptor<UserEntity> saved = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(saved.capture());
        return saved.getValue();
    }

    private UserEntity linkedUser(RoleEntity... roles) {
        UserEntity user = user(roles);
        when(userRepository.findByKeycloakId(ID)).thenReturn(Optional.of(user));
        return user;
    }

    private static UserEntity user(RoleEntity... roles) {
        return UserEntity.builder().keycloakId(ID).email(EMAIL).roles(new HashSet<>(List.of(roles))).build();
    }

    private static Set<String> names(UserEntity user) {
        return user.getRoles().stream().map(RoleEntity::getName).collect(Collectors.toSet());
    }

    private static RoleEntity role(String name) {
        return RoleEntity.builder().name(name).build();
    }
}
