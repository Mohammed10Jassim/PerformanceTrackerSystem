package com.pt.PerformanceTracker.security.keycloak.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Getter
@Setter
@ConfigurationProperties(prefix = "keycloak.admin")
public class KeycloakAdminProperties
{
    private String serverUrl;
    private String realm;
    private String clientId;
    private String clientSecret;
    private String targetRealm;

    /** Without timeouts a hanging Keycloak would block requests and their database connections forever. */
    private Duration connectTimeout = Duration.ofSeconds(5);

    private Duration readTimeout = Duration.ofSeconds(30);
}