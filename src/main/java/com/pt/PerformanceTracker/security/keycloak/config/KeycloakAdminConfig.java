package com.pt.PerformanceTracker.security.keycloak.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.JacksonProvider;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.admin.client.spi.ResteasyClientClassicProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class KeycloakAdminConfig
{

    private final KeycloakAdminProperties properties;


    @PostConstruct
    public void validateProperties() {

        log.info("Keycloak Server URL : {}", properties.getServerUrl());
        log.info("Keycloak Realm      : {}", properties.getRealm());
        log.info("Keycloak Client ID  : {}", properties.getClientId());

        if (properties.getClientSecret() == null || properties.getClientSecret().isBlank()) {
            log.warn("keycloak.admin.client-secret is empty - /keycloak/** and user role updates will fail");
        }
    }

    @Bean
    public Keycloak keycloakAdminClient()
    {

        return KeycloakBuilder.builder()
                .serverUrl(properties.getServerUrl())
                .realm(properties.getRealm())
                .clientId(properties.getClientId())
                .clientSecret(properties.getClientSecret())
                .grantType(OAuth2Constants.CLIENT_CREDENTIALS)
                .resteasyClient(ResteasyClientClassicProvider.createClientBuilder()
                        .connectTimeout(properties.getConnectTimeout().toMillis(), TimeUnit.MILLISECONDS)
                        .readTimeout(properties.getReadTimeout().toMillis(), TimeUnit.MILLISECONDS)
                        .register(JacksonProvider.class, 100)
                        .build())
                .build();
    }
}