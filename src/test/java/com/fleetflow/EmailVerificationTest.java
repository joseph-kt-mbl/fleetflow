package com.fleetflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

/**
 * Email verification (UC-01 alternative flow) with verification REQUIRED and the invitation token NOT exposed,
 * i.e. the production settings. The "emails" are captured instead of sent.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"fleetflow.email-verification.required=true", "fleetflow.invitations.expose-token=false"})
class EmailVerificationTest {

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
        final Map<String, String> verificationLinks = new ConcurrentHashMap<>();
        final Map<String, String> invitationLinks = new ConcurrentHashMap<>();
        final Map<String, String> resetLinks = new ConcurrentHashMap<>();

        @Override
        public void sendPasswordReset(String toEmail, String name, String resetLink) { resetLinks.put(toEmail, resetLink); }

        @Override
        public void sendEmailVerification(String toEmail, String name, String verificationLink) {
            verificationLinks.put(toEmail, verificationLink);
        }

        @Override
        public void sendInvitation(String toEmail, String inviterName, String companyName, String invitationLink) {
            invitationLinks.put(toEmail, invitationLink);
        }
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
            Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]*)\"").matcher(body);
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

    Res register(String company, String email, String password) throws Exception {
        return call("POST", "/api/v1/auth/register-company", null, """
                {"companyName":"%s","ownerName":"Owner","ownerEmail":"%s","password":"%s"}
                """.formatted(company, email, password));
    }

    Res login(String email, String password) throws Exception {
        return call("POST", "/api/v1/auth/login", null, "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    @Test
    void workspaceStaysPendingUntilTheOwnerVerifiesTheEmail() throws Exception {
        String email = "verify-" + UUID.randomUUID() + "@example.com";
        String password = "a-long-password-1";

        // registration: accepted but pending, no tokens
        Res reg = register("Verify Co", email, password);
        assertEquals(202, reg.status(), reg.body());
        assertEquals("VERIFICATION_REQUIRED", reg.field("status"));
        assertNull(reg.field("accessToken"), "no tokens before verification");
        String firstLink = mail.verificationLinks.get(email);
        assertNotNull(firstLink, "a verification email was sent");

        // cannot sign in yet, with a specific error
        Res early = login(email, password);
        assertEquals(403, early.status(), early.body());
        assertEquals("EMAIL_NOT_VERIFIED", early.field("code"));

        // resend: always 202; unknown address sends nothing; the cooldown prevents a second email
        assertEquals(202, call("POST", "/api/v1/auth/resend-verification", null, "{\"email\":\"" + email + "\"}").status());
        assertEquals(firstLink, mail.verificationLinks.get(email), "inside the cooldown nothing new is sent");
        String stranger = "nobody-" + UUID.randomUUID() + "@example.com";
        assertEquals(202, call("POST", "/api/v1/auth/resend-verification", null, "{\"email\":\"" + stranger + "\"}").status());
        assertFalse(mail.verificationLinks.containsKey(stranger));

        // bad tokens
        assertEquals(409, call("POST", "/api/v1/auth/verify-email", null, "{\"token\":\"not-a-real-token\"}").status());
        assertEquals(400, call("POST", "/api/v1/auth/verify-email", null, "{}").status());

        // the real link activates the workspace
        assertEquals(204, call("POST", "/api/v1/auth/verify-email", null,
                "{\"token\":\"" + tokenFrom(firstLink) + "\"}").status());
        assertEquals(409, call("POST", "/api/v1/auth/verify-email", null,
                "{\"token\":\"" + tokenFrom(firstLink) + "\"}").status(), "single use");

        Res ok = login(email, password);
        assertEquals(200, ok.status(), ok.body());
        assertEquals("ACTIVE", call("GET", "/api/v1/tenant", ok.field("accessToken"), null).field("status"));

        // a verified owner creating another company gets it active at once, with tokens
        Res second = register("Second Co", email, password);
        assertEquals(201, second.status(), second.body());
        assertNotNull(second.field("accessToken"));
    }

    @Test
    void passwordResetAlsoProvesTheMailbox() throws Exception {
        String email = "reset-verify-" + UUID.randomUUID() + "@example.com";
        assertEquals(202, register("Reset Verify Co", email, "a-long-password-1").status());
        assertEquals(403, login(email, "a-long-password-1").status());

        assertEquals(202, call("POST", "/api/v1/auth/forgot-password", null, "{\"email\":\"" + email + "\"}").status());
        String link = mail.resetLinks.get(email);
        assertNotNull(link);
        assertEquals(204, call("POST", "/api/v1/auth/reset-password", null,
                "{\"token\":\"" + tokenFrom(link) + "\",\"newPassword\":\"a-new-password-22\"}").status());

        Res ok = login(email, "a-new-password-22");
        assertEquals(200, ok.status(), "the reset link proved the mailbox, so the workspace is active: " + ok.body());
    }

    @Test
    void invitationLinkProvesTheMailboxOfANewUser() throws Exception {
        String ownerEmail = "owner-" + UUID.randomUUID() + "@example.com";
        String password = "a-long-password-1";
        assertEquals(202, register("Invite Co", ownerEmail, password).status());
        assertEquals(204, call("POST", "/api/v1/auth/verify-email", null,
                "{\"token\":\"" + tokenFrom(mail.verificationLinks.get(ownerEmail)) + "\"}").status());
        String ownerToken = login(ownerEmail, password).field("accessToken");

        // the token is NOT returned to the inviter; it travels only by email
        String invitee = "invitee-" + UUID.randomUUID() + "@example.com";
        Res inv = call("POST", "/api/v1/invitations", ownerToken, "{\"email\":\"" + invitee + "\",\"role\":\"DISPATCHER\"}");
        assertEquals(201, inv.status(), inv.body());
        assertTrue(inv.body().contains("\"token\":null"), "token must not be exposed: " + inv.body());
        String link = mail.invitationLinks.get(invitee);
        assertNotNull(link, "invitation email was sent");

        Res accepted = call("POST", "/api/v1/invitations/accept", null,
                "{\"token\":\"" + tokenFrom(link) + "\",\"name\":\"Dina\",\"password\":\"" + password + "\"}");
        assertEquals(200, accepted.status(), accepted.body());
        assertEquals("DISPATCHER", accepted.field("role"));

        // the invitee's address is now verified: registering their own company is active immediately
        Res own = register("Dina Co", invitee, password);
        assertEquals(201, own.status(), "verified through the invitation: " + own.body());
    }
}
