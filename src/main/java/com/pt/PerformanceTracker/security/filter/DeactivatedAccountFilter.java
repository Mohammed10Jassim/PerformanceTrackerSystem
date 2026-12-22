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

/*
 * Blocks every request from a PMS user who is disabled or whose employee is
 * inactive, even while their Keycloak access token is still valid.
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

        if (authentication instanceof JwtAuthenticationToken jwtAuthenticationToken
                && userRepository.isDeactivatedByKeycloakId(jwtAuthenticationToken.getToken().getSubject()))
        {
            log.warn("Blocked request from deactivated account {} on {} {}", jwtAuthenticationToken.getToken().getSubject(), request.getMethod(), request.getRequestURI());

            ApiResponse<?> apiResponse = ApiResponse.<Void>builder()
                    .success(false)
                    .status(HttpServletResponse.SC_FORBIDDEN)
                    .message("Your account has been deactivated. Please contact HR.")
                    .build();

            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(objectMapper.writeValueAsString(apiResponse));
            return;
        }

        filterChain.doFilter(request, response);
    }
}
