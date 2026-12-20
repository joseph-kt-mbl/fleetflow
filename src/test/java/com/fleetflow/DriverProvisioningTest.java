package com.fleetflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashSet;
import java.util.Set;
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
 * Inviting a DRIVER member must create the driver record dispatch reads, so the assign dialog is never
 * empty for a driver who exists as a user. Provisioning is idempotent and links existing drivers by email.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DriverProvisioningTest {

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
            Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]*)\"").matcher(body);
            return m.find() ? m.group(1) : null;
        }
        boolean has(String fragment) { return body.contains(fragment); }
    }

    Res call(String method, String path, String token, String json) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json");
        if (token != null) b.header("Authorization", "Bearer " + token);
        b.method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        return new Res(r.statusCode(), r.body());
    }

    String register() throws Exception {
        String email = "owner-" + UUID.randomUUID() + "@example.com";
        Res r = call("POST", "/api/v1/auth/register-company", null, """
                {"companyName":"Provisioning Co","ownerName":"Owner","ownerEmail":"%s","password":"a-long-password-1"}
                """.formatted(email));
        assertEquals(201, r.status(), r.body());
        return r.field("accessToken");
    }

    String invite(String ownerToken, String email, String role) throws Exception {
        Res r = call("POST", "/api/v1/invitations", ownerToken, """
                {"email":"%s","role":"%s"}
                """.formatted(email, role));
        assertEquals(201, r.status(), r.body());
        String token = r.field("token");
        assertNotNull(token, r.body());
        return token;
    }

    String accept(String invitationToken, String name) throws Exception {
        Res r = call("POST", "/api/v1/invitations/accept", null, """
                {"token":"%s","name":"%s","password":"a-long-password-1"}
                """.formatted(invitationToken, name));
        assertEquals(200, r.status(), r.body());
        return r.field("accessToken");
    }

    @Test
    void driverInvitationProvisionsAnEligibleDriver() throws Exception {
        String owner = register();
        String email = "mila-" + UUID.randomUUID() + "@example.com";
        String driver = accept(invite(owner, email, "DRIVER"), "Mila Kok");

        Res drivers = call("GET", "/api/v1/drivers", owner, null);
        assertEquals(200, drivers.status(), drivers.body());
        assertTrue(drivers.has("\"firstName\":\"Mila\""), drivers.body());
        assertTrue(drivers.has("\"lastName\":\"Kok\""), drivers.body());
        assertTrue(drivers.has("\"provisionalLicense\":true"), drivers.body());
        assertFalse(drivers.has("\"userId\":null"), drivers.body());

        // The login is linked, so the driver surface works immediately.
        Res mine = call("GET", "/api/v1/assignments/my", driver, null);
        assertEquals(200, mine.status(), mine.body());

        // And the real bug: the driver is offered by dispatch for a shipment window.
        Res customer = call("POST", "/api/v1/customers", owner, """
                {"name":"Bluefin","contactName":"Noor Aydin","email":"noor@bluefin.test","phone":null,"userId":null}
                """);
        assertEquals(201, customer.status(), customer.body());
        Res shipment = call("POST", "/api/v1/shipments", owner, """
                {"customerId":"%s","pickup":{"address":"Waalkade 12","city":"Rotterdam","country":"Netherlands"},
                 "destination":{"address":"Stationsplein 1","city":"Utrecht","country":"Netherlands"},
                 "cargoDescription":"Pallets","weightKg":100,"volume":2,
                 "requestedPickupAt":"2026-07-01T08:00:00Z","requestedDeliveryBy":"2026-07-01T18:00:00Z","submit":true}
                """.formatted(customer.field("id")));
        assertEquals(201, shipment.status(), shipment.body());

        Res eligible = call("GET", "/api/v1/dispatch/eligible?shipmentId=" + shipment.field("id")
                + "&start=2026-07-01T08:00:00Z&end=2026-07-01T18:00:00Z", owner, null);
        assertEquals(200, eligible.status(), eligible.body());
        assertTrue(eligible.has("\"firstName\":\"Mila\""), eligible.body());
        assertTrue(eligible.has("\"ineligibleDrivers\":[]"), eligible.body());
    }

    @Test
    void nonDriverInvitationDoesNotCreateADriver() throws Exception {
        String owner = register();
        accept(invite(owner, "dispatcher-" + UUID.randomUUID() + "@example.com", "DISPATCHER"), "Dana Dispatcher");

        Res drivers = call("GET", "/api/v1/drivers", owner, null);
        assertEquals(200, drivers.status(), drivers.body());
        assertTrue(drivers.has("\"totalElements\":0"), drivers.body());
    }

    @Test
    void promotingAMemberToDriverProvisionsTheDriver() throws Exception {
        String owner = register();
        String email = "promo-" + UUID.randomUUID() + "@example.com";
        accept(invite(owner, email, "DISPATCHER"), "Pat Promoted");

        Res members = call("GET", "/api/v1/memberships", owner, null);
        assertEquals(200, members.status(), members.body());
        Matcher m = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"[^}]*?\"email\"\\s*:\\s*\"" + Pattern.quote(email) + "\"")
                .matcher(members.body());
        assertTrue(m.find(), members.body());

        Res updated = call("PATCH", "/api/v1/memberships/" + m.group(1), owner, "{\"role\":\"DRIVER\"}");
        assertEquals(200, updated.status(), updated.body());

        Res drivers = call("GET", "/api/v1/drivers", owner, null);
        assertTrue(drivers.has("\"totalElements\":1"), drivers.body());
        assertTrue(drivers.has("\"provisionalLicense\":true"), drivers.body());
    }

    @Test
    void anExistingUnlinkedDriverIsLinkedInsteadOfDuplicated() throws Exception {
        String owner = register();
        String email = "existing-" + UUID.randomUUID() + "@example.com";
        Res created = call("POST", "/api/v1/drivers", owner, """
                {"firstName":"Mila","lastName":"Kok","email":"%s","licenseNumber":"REAL-7001","licenseExpiry":"2030-01-01"}
                """.formatted(email));
        assertEquals(201, created.status(), created.body());

        accept(invite(owner, email, "DRIVER"), "Mila Kok");

        Res drivers = call("GET", "/api/v1/drivers", owner, null);
        assertTrue(drivers.has("\"totalElements\":1"), drivers.body());
        assertTrue(drivers.has("\"licenseNumber\":\"REAL-7001\""), drivers.body());
        assertFalse(drivers.has("\"provisionalLicense\":true"), drivers.body());
        assertFalse(drivers.has("\"userId\":null"), drivers.body());
    }

    @Test
    void eachDriverInvitationGetsItsOwnProvisionalLicence() throws Exception {
        String owner = register();
        accept(invite(owner, "first-" + UUID.randomUUID() + "@example.com", "DRIVER"), "First Driver");
        accept(invite(owner, "second-" + UUID.randomUUID() + "@example.com", "DRIVER"), "Second Driver");

        Res drivers = call("GET", "/api/v1/drivers", owner, null);
        assertTrue(drivers.has("\"totalElements\":2"), drivers.body());
        Matcher m = Pattern.compile("\"licenseNumber\":\"(PENDING-[A-Z0-9]+)\"").matcher(drivers.body());
        Set<String> licenses = new HashSet<>();
        while (m.find()) licenses.add(m.group(1));
        assertEquals(2, licenses.size(), drivers.body());
    }
}
