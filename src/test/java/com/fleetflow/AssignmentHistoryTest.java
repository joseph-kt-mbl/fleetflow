package com.fleetflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

/** Assignment history per driver, vehicle and shipment (FR-FLT-08). */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AssignmentHistoryTest {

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
        long count(String regex) { return Pattern.compile(regex).matcher(body).results().count(); }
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
        String email = "hist-" + UUID.randomUUID() + "@example.com";
        Res r = call("POST", "/api/v1/auth/register-company", null, """
                {"companyName":"History Co","ownerName":"Owner","ownerEmail":"%s","password":"a-long-password-1"}
                """.formatted(email));
        assertEquals(201, r.status(), r.body());
        return r.field("accessToken");
    }

    String create(String path, String token, String json) throws Exception {
        Res r = call("POST", path, token, json);
        assertEquals(201, r.status(), r.body());
        return r.field("id");
    }

    String shipment(String token, String customer) throws Exception {
        return create("/api/v1/shipments", token, """
                {"customerId":"%s","pickup":{"address":"a","city":"b","country":"c"},
                 "destination":{"address":"d","city":"e","country":"f"},"cargoDescription":"x","weightKg":100,
                 "requestedPickupAt":"2030-01-01T08:00:00Z","requestedDeliveryBy":"2030-01-02T08:00:00Z"}
                """.formatted(customer));
    }

    String assign(String token, String shipment, String driver, String vehicle, int day) throws Exception {
        String d = java.time.LocalDate.of(2031, 1, 1).plusDays(day).toString();
        return create("/api/v1/assignments", token, """
                {"shipmentId":"%s","driverId":"%s","vehicleId":"%s","plannedStart":"%sT08:00:00Z","plannedEnd":"%sT20:00:00Z"}
                """.formatted(shipment, driver, vehicle, d, d));
    }

    @Test
    void historyPerDriverVehicleAndShipment() throws Exception {
        String a = register();
        String b = register();
        String customer = create("/api/v1/customers", a, "{\"name\":\"Acme\",\"contactName\":\"John Doe\"}");
        String v1 = create("/api/v1/vehicles", a, "{\"registrationNumber\":\"H1" + UUID.randomUUID().toString().substring(0, 6)
                + "\",\"make\":\"m\",\"model\":\"m\",\"type\":\"TRUCK\",\"capacityKg\":5000}");
        String v2 = create("/api/v1/vehicles", a, "{\"registrationNumber\":\"H2" + UUID.randomUUID().toString().substring(0, 6)
                + "\",\"make\":\"m\",\"model\":\"m\",\"type\":\"TRUCK\",\"capacityKg\":5000}");
        String d1 = create("/api/v1/drivers", a, "{\"firstName\":\"A\",\"lastName\":\"One\",\"licenseNumber\":\"L1"
                + UUID.randomUUID().toString().substring(0, 6) + "\",\"licenseExpiry\":\"2099-01-01\"}");
        String d2 = create("/api/v1/drivers", a, "{\"firstName\":\"B\",\"lastName\":\"Two\",\"licenseNumber\":\"L2"
                + UUID.randomUUID().toString().substring(0, 6) + "\",\"licenseExpiry\":\"2099-01-01\"}");

        // shipment 1: assigned, cancelled, assigned again, delivered
        String s1 = shipment(a, customer);
        String a1 = assign(a, s1, d1, v1, 1);
        assertEquals(200, call("POST", "/api/v1/assignments/" + a1 + "/cancel", a, "{\"reason\":\"Truck broke down\"}").status());
        String a2 = assign(a, s1, d1, v1, 2);
        for (String st : new String[] {"PICKED_UP", "IN_TRANSIT", "DELIVERED"}) {
            assertEquals(200, call("POST", "/api/v1/shipments/" + s1 + "/status-updates", a, "{\"status\":\"" + st + "\"}").status());
        }
        // shipment 2: assigned to driver 1, then reassigned to driver 2
        String s2 = shipment(a, customer);
        String a3 = assign(a, s2, d1, v2, 3);
        Res re = call("POST", "/api/v1/assignments/" + a3 + "/reassign", a, ("{\"driverId\":\"%s\",\"vehicleId\":\"%s\","
                + "\"plannedStart\":\"2031-01-04T08:00:00Z\",\"plannedEnd\":\"2031-01-04T20:00:00Z\",\"reason\":\"Sick\"}").formatted(d2, v2));
        assertEquals(200, re.status(), re.body());

        // driver 1: three assignments (cancelled, completed, cancelled); driver 2: one
        Res h1 = call("GET", "/api/v1/drivers/" + d1 + "/assignments", a, null);
        assertEquals(200, h1.status(), h1.body());
        assertTrue(h1.body().contains("\"totalElements\":3"), h1.body());
        assertEquals(2, h1.count("\"status\":\"CANCELLED\""), h1.body());
        assertEquals(1, h1.count("\"status\":\"COMPLETED\""), h1.body());
        assertTrue(h1.body().contains("SHP-"), "rows carry the shipment reference: " + h1.body());
        assertTrue(call("GET", "/api/v1/drivers/" + d1 + "/assignments?status=COMPLETED", a, null).body().contains("\"totalElements\":1"));
        assertTrue(call("GET", "/api/v1/drivers/" + d2 + "/assignments", a, null).body().contains("\"totalElements\":1"));

        // paging
        Res page = call("GET", "/api/v1/drivers/" + d1 + "/assignments?size=1&page=0", a, null);
        assertTrue(page.body().contains("\"totalElements\":3") && page.body().contains("\"totalPages\":3"), page.body());

        // vehicles: v1 had two assignments, v2 had two
        assertTrue(call("GET", "/api/v1/vehicles/" + v1 + "/assignments", a, null).body().contains("\"totalElements\":2"));
        assertTrue(call("GET", "/api/v1/vehicles/" + v2 + "/assignments", a, null).body().contains("\"totalElements\":2"));

        // shipment: oldest first, with the cancel reason
        Res sh = call("GET", "/api/v1/shipments/" + s1 + "/assignments", a, null);
        assertEquals(200, sh.status(), sh.body());
        assertEquals(2, sh.count("\"shipmentReference\""), sh.body());
        assertTrue(sh.body().indexOf("CANCELLED") < sh.body().indexOf("COMPLETED"), "oldest first: " + sh.body());
        assertTrue(sh.body().contains("Truck broke down"), sh.body());

        // company B sees nothing of A's
        assertEquals(404, call("GET", "/api/v1/drivers/" + d1 + "/assignments", b, null).status());
        assertEquals(404, call("GET", "/api/v1/vehicles/" + v1 + "/assignments", b, null).status());
        assertEquals(404, call("GET", "/api/v1/shipments/" + s1 + "/assignments", b, null).status());
        assertEquals(404, call("GET", "/api/v1/drivers/" + UUID.randomUUID() + "/assignments", a, null).status());
    }
}
