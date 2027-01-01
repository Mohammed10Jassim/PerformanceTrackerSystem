package com.pt.PerformanceTracker.security.filter;

import com.pt.PerformanceTracker.common.response.ApiResponse;
import com.pt.PerformanceTracker.organization.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Optional;

/*
 * Blocks every request from a PMS user who is disabled, whose employee is inactive
 * or whose account was deleted, even while their Keycloak access token is still valid.
 * A new installation has no PMS users yet, so accounts without one pass until the
 * first active admin exists; otherwise nobody could create employees and run the sync.
 * Not a @Component: it is registered only inside the security filter chain.
 */
@Slf4j
@RequiredArgsConstructor
public class DeactivatedAccountFilter extends OncePerRequestFilter
{
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException
    {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        String refusal = authentication instanceof JwtAuthenticationToken jwtAuthenticationToken
                ? refusalFor(jwtAuthenticationToken.getToken().getSubject())
                : null;

        if (refusal != null)
        {
            log.warn("Blocked request from deactivated or unlinked account {} on {} {}", authentication.getName(), request.getMethod(), request.getRequestURI());

            ApiResponse<?> apiResponse = ApiResponse.<Void>builder()
                    .success(false)
                    .status(HttpServletResponse.SC_FORBIDDEN)
                    .message(refusal)
                    .build();

            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(objectMapper.writeValueAsString(apiResponse));
            return;
        }

        filterChain.doFilter(request, response);
    }

    /* The message to refuse this account with, or null when it may continue. */
    private String refusalFor(String keycloakId)
    {
        Optional<Boolean> access = userRepository.findAccessByKeycloakId(keycloakId);

        if (access.isPresent())
        {
            return access.get() ? null : "Your account has been deactivated. Please contact HR.";
        }

        return userRepository.existsActiveAdmin()
                ? "Your account is not linked to an employee record in the Performance Tracker. Please contact HR."
                : null;
    }
}
