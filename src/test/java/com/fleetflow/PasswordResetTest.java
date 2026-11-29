package com.fleetflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.fleetflow.identity.MailService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Password reset over real HTTP; the "email" is captured instead of being sent. */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PasswordResetTest {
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

    static class CapturingMailService implements MailService {
        final Map<String, String> links = new ConcurrentHashMap<>();

        @Override
        public void sendPasswordReset(String toEmail, String name, String resetLink) {
            links.put(toEmail, resetLink);
        }

        @Override
        public void sendEmailVerification(String toEmail, String name, String verificationLink) { }

        @Override
        public void sendInvitation(String toEmail, String inviterName, String companyName, String invitationLink) { }
    }

    @TestConfiguration
    static class MailConfig {
        @Bean
        @Primary
        CapturingMailService capturingMailService() { return new CapturingMailService(); }
    }

    @Value("${local.server.port}")
    int port;

    @Autowired
    CapturingMailService mail;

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

    static String tokenFrom(String link) { return link.substring(link.indexOf("token=") + "token=".length()); }

    @Test
    void resetFlow() throws Exception {
        String email = "reset-" + UUID.randomUUID() + "@example.com";
        String oldPassword = "old-password-123";
        String newPassword = "new-password-456";

        Res reg = call("POST", "/api/v1/auth/register-company", null, """
                {"companyName":"Reset Co","ownerName":"Owner","ownerEmail":"%s","password":"%s"}
                """.formatted(email, oldPassword));
        assertEquals(201, reg.status(), reg.body());
        String oldAccessToken = reg.field("accessToken");
        String oldRefreshToken = reg.field("refreshToken");
        assertNotNull(oldAccessToken);
        assertEquals(200, call("GET", "/api/v1/me", oldAccessToken, null).status());

        // unknown email: same answer, nothing sent (no account enumeration)
        String unknown = "nobody-" + UUID.randomUUID() + "@example.com";
        assertEquals(202, call("POST", "/api/v1/auth/forgot-password", null, "{\"email\":\"" + unknown + "\"}").status());
        assertFalse(mail.links.containsKey(unknown));

        // known email: a link is "sent"; a second request inside the cooldown sends nothing new
        assertEquals(202, call("POST", "/api/v1/auth/forgot-password", null, "{\"email\":\"" + email + "\"}").status());
        String link = mail.links.get(email);
        assertNotNull(link);
        assertEquals(202, call("POST", "/api/v1/auth/forgot-password", null, "{\"email\":\"" + email + "\"}").status());
        assertEquals(link, mail.links.get(email));
        String token = tokenFrom(link);

        // validation and bad tokens
        assertEquals(400, call("POST", "/api/v1/auth/reset-password", null,
                "{\"token\":\"" + token + "\",\"newPassword\":\"short\"}").status());
        assertEquals(409, call("POST", "/api/v1/auth/reset-password", null,
                "{\"token\":\"not-a-real-token\",\"newPassword\":\"" + newPassword + "\"}").status());

        // JWT "iat" has one-second precision; make sure the reset happens in a later second than the first login
        Thread.sleep(1100);
        assertEquals(204, call("POST", "/api/v1/auth/reset-password", null,
                "{\"token\":\"" + token + "\",\"newPassword\":\"" + newPassword + "\"}").status());

        // the token is single-use
        assertEquals(409, call("POST", "/api/v1/auth/reset-password", null,
                "{\"token\":\"" + token + "\",\"newPassword\":\"" + newPassword + "\"}").status());

        // old password no longer works, new one does
        assertEquals(401, call("POST", "/api/v1/auth/login", null,
                "{\"email\":\"" + email + "\",\"password\":\"" + oldPassword + "\"}").status());
        Res login = call("POST", "/api/v1/auth/login", null,
                "{\"email\":\"" + email + "\",\"password\":\"" + newPassword + "\"}");
        assertEquals(200, login.status(), login.body());

        // sessions created before the reset are rejected; the new one works
        assertEquals(401, call("GET", "/api/v1/me", oldAccessToken, null).status());
        assertEquals(401, call("POST", "/api/v1/auth/refresh", null,
                "{\"refreshToken\":\"" + oldRefreshToken + "\"}").status());
        assertEquals(200, call("GET", "/api/v1/me", login.field("accessToken"), null).status());
    }
}
