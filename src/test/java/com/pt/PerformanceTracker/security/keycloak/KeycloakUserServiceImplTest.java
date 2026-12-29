package com.pt.PerformanceTracker.security.keycloak;

import com.pt.PerformanceTracker.security.keycloak.config.KeycloakAdminProperties;
import com.pt.PerformanceTracker.security.keycloak.serviceImpl.KeycloakUserServiceImpl;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.ClientsResource;
import org.keycloak.admin.client.resource.RoleScopeResource;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KeycloakUserServiceImplTest {

    @Test
    void effectiveRolesIncludeInheritedOnes() {
        KeycloakAdminProperties properties = new KeycloakAdminProperties();
        properties.setTargetRealm("rkt");

        ClientRepresentation client = new ClientRepresentation();
        client.setId("client-uuid");

        RoleScopeResource clientRoles = mock(RoleScopeResource.class);
        when(clientRoles.listEffective()).thenReturn(List.of(new RoleRepresentation("EMPLOYEE", null, false)));

        Keycloak keycloak = mock(Keycloak.class, RETURNS_DEEP_STUBS);
        when(keycloak.realm("rkt").clients().findByClientId("performance-tracker")).thenReturn(List.of(client));
        when(keycloak.realm("rkt").users().get("kc-1").roles().clientLevel("client-uuid")).thenReturn(clientRoles);

        assertThat(new KeycloakUserServiceImpl(keycloak, properties).getEffectiveClientRoles("kc-1"))
                .containsExactly("EMPLOYEE");
        verify(clientRoles, never()).listAll();
    }

    @Test
    void clientIsLookedUpOnlyOnce() {
        KeycloakAdminProperties properties = new KeycloakAdminProperties();
        properties.setTargetRealm("rkt");

        ClientRepresentation client = new ClientRepresentation();
        client.setId("client-uuid");

        ClientsResource clients = mock(ClientsResource.class, RETURNS_DEEP_STUBS);
        when(clients.findByClientId("performance-tracker")).thenReturn(List.of(client));

        Keycloak keycloak = mock(Keycloak.class, RETURNS_DEEP_STUBS);
        when(keycloak.realm("rkt").clients()).thenReturn(clients);

        KeycloakUserServiceImpl service = new KeycloakUserServiceImpl(keycloak, properties);
        service.findAllUsers();
        service.findAllUsers();
        service.getEffectiveClientRoles("kc-1");

        verify(clients, times(1)).findByClientId("performance-tracker");
    }
}
