package com.pt.PerformanceTracker.common.config;

import com.pt.PerformanceTracker.security.service.CustomUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;

import java.util.Optional;

@Configuration
@RequiredArgsConstructor
public class JpaAuditConfig {

    private final CustomUserService customUserService;

    @Bean
    public AuditorAware<String> auditorAware() {

        return () ->
        {
            try
            {
                String email = customUserService.getCurrentEmail();

                if (email != null && !email.isBlank())
                {
                    return Optional.of(email);
                }

                return Optional.of("SYSTEM");

            }
            catch (IllegalStateException e)
            {
                return Optional.of("SYSTEM");
            }
        };
    }
}