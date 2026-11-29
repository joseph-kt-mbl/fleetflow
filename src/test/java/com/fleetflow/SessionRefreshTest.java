package com.fleetflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Refresh-token rotation, theft detection, logout and "sign out everywhere".
 * reuse-grace=0s makes a second use of a refresh token count as theft immediately (the default is 10 s).
 */

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "fleetflow.session.reuse-grace=0s")
class SessionRefreshTest {
    @Container
    static PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17")
                    .withDatabaseName("fleetflow_test")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }
    @Value("${local.server.port}")
    int port;

    private final HttpClient http = HttpClient.newHttpClient();

    record Res(int status, String body) {
        String field(String name) {
            Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
            return m.find() ? m.group(1) : null;
        }
    }

    Res call(String method, String path, String token, String json) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json");
        if (token != null) b.header("Authorization", "Bearer " + token);
        b.method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        return new Res(r.statusCode(), r.body());
    }

    Res login(String email, String password) throws Exception {
        Res r = call("POST", "/api/v1/auth/login", null, "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
        assertEquals(200, r.status(), r.body());
        return r;
    }

    Res refresh(String refreshToken) throws Exception {
        return call("POST", "/api/v1/auth/refresh", null, "{\"refreshToken\":\"" + refreshToken + "\"}");
    }

    @Test
    void rotationTheftDetectionAndLogout() throws Exception {
        String email = "sess-" + UUID.randomUUID() + "@example.com";
        String password = "a-long-password-1";
        Res reg = call("POST", "/api/v1/auth/register-company", null, """
                {"companyName":"Session Co","ownerName":"Owner","ownerEmail":"%s","password":"%s"}
                """.formatted(email, password));
        assertEquals(201, reg.status(), reg.body());
        String access1 = reg.field("accessToken");
        String refresh1 = reg.field("refreshToken");
        assertNotNull(refresh1);
        assertEquals(200, call("GET", "/api/v1/me", access1, null).status());

        // --- rotation: a new pair is issued and the old access token keeps working until it expires
        Res r2 = refresh(refresh1);
        assertEquals(200, r2.status(), r2.body());
        String access2 = r2.field("accessToken");
        String refresh2 = r2.field("refreshToken");
        assertNotEquals(refresh1, refresh2);
        assertEquals(200, call("GET", "/api/v1/me", access2, null).status());
        assertEquals(200, call("GET", "/api/v1/vehicles", access2, null).status());

        // --- theft detection: reusing the first refresh token revokes the whole session
        assertEquals(401, refresh(refresh1).status());
        assertEquals(401, refresh(refresh2).status());
        assertEquals(401, call("GET", "/api/v1/me", access2, null).status());
        assertEquals(401, call("GET", "/api/v1/me", access1, null).status());

        // --- logout with the refresh token only (no Authorization header)
        Res l1 = login(email, password);
        assertEquals(204, call("POST", "/api/v1/auth/logout", null,
                "{\"refreshToken\":\"" + l1.field("refreshToken") + "\"}").status());
        assertEquals(401, call("GET", "/api/v1/me", l1.field("accessToken"), null).status());
        assertEquals(401, refresh(l1.field("refreshToken")).status());
        // logout is idempotent
        assertEquals(204, call("POST", "/api/v1/auth/logout", null,
                "{\"refreshToken\":\"" + l1.field("refreshToken") + "\"}").status());
        assertEquals(204, call("POST", "/api/v1/auth/logout", null, null).status());

        // --- sessions are independent: ending one leaves the other alive
        Res a = login(email, password);
        Res b = login(email, password);
        assertEquals(204, call("POST", "/api/v1/auth/logout", a.field("accessToken"), null).status());
        assertEquals(401, call("GET", "/api/v1/me", a.field("accessToken"), null).status());
        assertEquals(200, call("GET", "/api/v1/me", b.field("accessToken"), null).status());

        // --- sign out everywhere
        assertEquals(204, call("POST", "/api/v1/auth/logout-all", b.field("accessToken"), null).status());
        assertEquals(401, call("GET", "/api/v1/me", b.field("accessToken"), null).status());
        assertEquals(401, refresh(b.field("refreshToken")).status());

        // --- bad input
        assertEquals(401, refresh("not-a-real-refresh-token").status());
        assertEquals(400, call("POST", "/api/v1/auth/refresh", null, "{}").status());
    }
}
