package com.pt.PerformanceTracker.organization.employee;

import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.organization.user.repository.UserRepository;
import com.pt.PerformanceTracker.organization.departmentDesignation.repository.DepartmentDesignationRepository;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.organization.employee.mapper.EmployeeMapper;
import com.pt.PerformanceTracker.organization.employee.repository.EmployeeRepository;
import com.pt.PerformanceTracker.organization.employee.serviceImpl.EmployeeServiceImpl;
import com.pt.PerformanceTracker.common.exception.ResourceAlreadyActiveException;
import com.pt.PerformanceTracker.security.access.AccessScopeService;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserService;
import com.pt.PerformanceTracker.security.service.CustomUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** An employee's login follows their active status, in PMS and in Keycloak. */
class EmployeeStatusTest {

    private final EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final KeycloakUserService keycloakUserService = mock(KeycloakUserService.class);
    private final EmployeeServiceImpl service = new EmployeeServiceImpl(
            employeeRepository,
            mock(DepartmentDesignationRepository.class),
            mock(EmployeeMapper.class),
            mock(AccessScopeService.class),
            mock(CustomUserService.class),
            userRepository,
            keycloakUserService
    );

    private final EmployeeEntity employee = new EmployeeEntity();
    private final UserEntity user = UserEntity.builder().keycloakId("kc-1").build();

    @BeforeEach
    void setUp() {
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(employee));
        when(employeeRepository.save(employee)).thenReturn(employee);
        when(userRepository.findByEmployeeId(1L)).thenReturn(Optional.of(user));
    }

    @Test
    void activatingRestoresTheLogin() {
        employee.setActive(false);
        user.setEnabled(false);

        service.activateEmployee(1L);

        assertThat(employee.getActive()).isTrue();
        assertThat(user.getEnabled()).isTrue();
        InOrder order = inOrder(userRepository, keycloakUserService);
        order.verify(userRepository).saveAndFlush(user);
        order.verify(keycloakUserService).updateUserEnabled("kc-1", true);
    }

    @Test
    void deactivatingBlocksTheLogin() {
        employee.setActive(true);
        user.setEnabled(true);

        service.deactivateEmployee(1L);

        assertThat(employee.getActive()).isFalse();
        assertThat(user.getEnabled()).isFalse();
        verify(keycloakUserService).updateUserEnabled("kc-1", false);
    }

    @Test
    void activatingAnEmployeeWithoutLoginWorks() {
        employee.setActive(false);
        when(userRepository.findByEmployeeId(1L)).thenReturn(Optional.empty());

        service.activateEmployee(1L);

        assertThat(employee.getActive()).isTrue();
        verify(keycloakUserService, never()).updateUserEnabled(any(), anyBoolean());
    }

    @Test
    void keycloakFailureIsPassedOnSoTheTransactionRollsBack() {
        employee.setActive(false);
        doThrow(new IllegalStateException("Keycloak down")).when(keycloakUserService).updateUserEnabled("kc-1", true);

        assertThatThrownBy(() -> service.activateEmployee(1L)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void activatingAnActiveEmployeeIsStillRejected() {
        employee.setActive(true);

        assertThatThrownBy(() -> service.activateEmployee(1L)).isInstanceOf(ResourceAlreadyActiveException.class);
        verify(keycloakUserService, never()).updateUserEnabled(any(), anyBoolean());
    }
}
