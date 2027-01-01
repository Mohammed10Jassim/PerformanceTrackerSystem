package com.pt.PerformanceTracker.security.filter;

import com.pt.PerformanceTracker.organization.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeactivatedAccountFilterTest
{
    private final UserRepository users = mock(UserRepository.class);

    @AfterEach
    void clearLogin()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void activeAccountPasses() throws Exception
    {
        when(users.findAccessByKeycloakId("someone")).thenReturn(Optional.of(true));

        assertPasses();
        verify(users, never()).existsActiveAdmin();
    }

    @Test
    void deactivatedAccountIsRefused() throws Exception
    {
        when(users.findAccessByKeycloakId("someone")).thenReturn(Optional.of(false));

        assertRefused("deactivated");
    }

    @Test
    void accountWithoutUserIsRefusedOnceAnAdminExists() throws Exception
    {
        when(users.findAccessByKeycloakId("someone")).thenReturn(Optional.empty());
        when(users.existsActiveAdmin()).thenReturn(true);

        assertRefused("not linked");
    }

    /** Otherwise nobody could create the first employees and run the sync. */
    @Test
    void accountWithoutUserPassesOnANewInstallation() throws Exception
    {
        when(users.findAccessByKeycloakId("someone")).thenReturn(Optional.empty());
        when(users.existsActiveAdmin()).thenReturn(false);

        assertPasses();
    }

    private void assertPasses() throws Exception
    {
        MockFilterChain chain = new MockFilterChain();
        send(chain);
        assertThat(chain.getRequest()).isNotNull();
    }

    private void assertRefused(String reason) throws Exception
    {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = send(chain);
        assertThat(chain.getRequest()).isNull();
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains(reason);
    }

    private MockHttpServletResponse send(MockFilterChain chain) throws Exception
    {
        Jwt token = Jwt.withTokenValue("token").header("alg", "none").subject("someone").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(token));
        MockHttpServletResponse response = new MockHttpServletResponse();
        new DeactivatedAccountFilter(users, JsonMapper.builder().build()).doFilter(new MockHttpServletRequest("GET", "/users"), response, chain);
        return response;
    }
}
