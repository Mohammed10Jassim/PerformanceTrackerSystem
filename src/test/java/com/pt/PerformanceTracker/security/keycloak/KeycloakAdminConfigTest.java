package com.pt.PerformanceTracker.security.keycloak;

import com.pt.PerformanceTracker.security.keycloak.config.KeycloakAdminConfig;
import com.pt.PerformanceTracker.security.keycloak.config.KeycloakAdminProperties;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import jakarta.ws.rs.ProcessingException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.keycloak.admin.client.Keycloak;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The real admin client against a local fake Keycloak. */
class KeycloakAdminConfigTest {

    private final CountDownLatch release = new CountDownLatch(1);
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(executor);
        server.createContext("/realms/rkt/protocol/openid-connect/token",
                exchange -> respond(exchange, "{\"access_token\":\"test\",\"expires_in\":300}"));
        server.createContext("/admin/realms/rkt/users",
                exchange -> respond(exchange, "[{\"id\":\"kc-1\",\"username\":\"anna\",\"unknownField\":1}]"));
        server.createContext("/admin/realms/slow/users", exchange -> {
            try {
                release.await();
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        release.countDown();
        server.stop(0);
        executor.shutdownNow();
    }

    @Test
    void readsUsers() {
        try (Keycloak keycloak = client(Duration.ofSeconds(30))) {
            assertThat(keycloak.realm("rkt").users().list(0, 100))
                    .singleElement()
                    .satisfies(user -> assertThat(user.getUsername()).isEqualTo("anna"));
        }
    }

    @Test
    @Timeout(10)
    void hangingKeycloakTimesOut() {
        try (Keycloak keycloak = client(Duration.ofMillis(300))) {
            assertThatThrownBy(() -> keycloak.realm("slow").users().list(0, 100))
                    .isInstanceOf(ProcessingException.class)
                    .hasRootCauseInstanceOf(SocketTimeoutException.class);
        }
    }

    @Test
    void defaultTimeoutsAreSet() {
        KeycloakAdminProperties properties = new KeycloakAdminProperties();

        assertThat(properties.getConnectTimeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(properties.getReadTimeout()).isEqualTo(Duration.ofSeconds(30));
    }

    private static void respond(HttpExchange exchange, String json) throws IOException {
        exchange.getRequestBody().readAllBytes();
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private Keycloak client(Duration readTimeout) {
        KeycloakAdminProperties properties = new KeycloakAdminProperties();
        properties.setServerUrl("http://localhost:" + server.getAddress().getPort());
        properties.setRealm("rkt");
        properties.setClientId("test");
        properties.setClientSecret("test");
        properties.setReadTimeout(readTimeout);
        return new KeycloakAdminConfig(properties).keycloakAdminClient();
    }
}
