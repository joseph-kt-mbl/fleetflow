package com.fleetflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Exercises the MVP scenario end to end over real HTTP, plus tenant isolation. */
@Testcontainers
@ActiveProfiles("local")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FleetFlowEndToEndTest {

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

    record Bin(int status, byte[] body, String contentType, String disposition) {}

    Bin download(String path, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (token != null) b.header("Authorization", "Bearer " + token);
        HttpResponse<byte[]> r = http.send(b.GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        return new Bin(r.statusCode(), r.body(),
                r.headers().firstValue("Content-Type").orElse(""),
                r.headers().firstValue("Content-Disposition").orElse(""));
    }

    String register(String company) throws Exception {
        String email = "owner-" + UUID.randomUUID() + "@example.com";
        Res r = call("POST", "/api/v1/auth/register-company", null, """
                {"companyName":"%s","contactEmail":"%s","ownerName":"Owner","ownerEmail":"%s","password":"a-long-password-1"}
                """.formatted(company, email, email));
        assertEquals(201, r.status(), r.body());
        String token = r.field("accessToken");
        assertNotNull(token);
        return token;
    }

    @Test
    void fullScenarioAndTenantIsolation() throws Exception {
        String a = register("Alpha Logistics");
        String b = register("Beta Freight");

        // --- fleet (tenant A)
        Res vehicle = call("POST", "/api/v1/vehicles", a, """
                {"registrationNumber":"ab-123","make":"Volvo","model":"FH","type":"TRUCK","capacityKg":5000}""");
        assertEquals(201, vehicle.status(), vehicle.body());
        String vehicleId = vehicle.field("id");
        assertEquals(409, call("POST", "/api/v1/vehicles", a, """
                {"registrationNumber":"AB-123","make":"Volvo","model":"FH","type":"TRUCK","capacityKg":5000}""").status());

        // --- tenant isolation: B cannot see or touch A's vehicle
        assertEquals(404, call("GET", "/api/v1/vehicles/" + vehicleId, b, null).status());
        assertEquals(404, call("PATCH", "/api/v1/vehicles/" + vehicleId, b, "{\"make\":\"X\"}").status());
        assertEquals(401, call("GET", "/api/v1/vehicles", null, null).status());

        Res driver = call("POST", "/api/v1/drivers", a, """
                {"firstName":"Ahmed","lastName":"B","licenseNumber":"LIC-1","licenseExpiry":"2099-01-01"}""");
        assertEquals(201, driver.status(), driver.body());
        String driverId = driver.field("id");

        Res customer = call("POST", "/api/v1/customers", a, "{\"name\":\"Acme\"}");
        assertEquals(400, customer.status(), customer.body());

        customer = call("POST", "/api/v1/customers", a, "{\"name\":\"Acme\",\"contactName\":\"John Doe\",\"jobTitle\":\"Manager\",\"email\":\"john@acme.com\",\"phone\":\"+213555123456\",\"userId\":null}");
        assertEquals(201, customer.status(), customer.body());
        String customerId = customer.field("id");
        assertEquals(404, call("GET", "/api/v1/customers/" + customerId, b, null).status());

        // --- shipment
        Res shipment = call("POST", "/api/v1/shipments", a, """
                {"customerId":"%s","pickup":{"address":"1 Main St","city":"Algiers","country":"DZ"},
                 "destination":{"address":"9 Port Rd","city":"Oran","country":"DZ"},
                 "cargoDescription":"Pallets","weightKg":800,
                 "requestedPickupAt":"2030-01-01T08:00:00Z","requestedDeliveryBy":"2030-01-02T08:00:00Z"}
                """.formatted(customerId));
        assertEquals(201, shipment.status(), shipment.body());
        String shipmentId = shipment.field("id");
        assertEquals("PENDING_DISPATCH", shipment.field("status"));
        assertEquals(404, call("GET", "/api/v1/shipments/" + shipmentId, b, null).status());

        // --- dispatch
        String assign = """
                {"shipmentId":"%s","driverId":"%s","vehicleId":"%s",
                 "plannedStart":"2030-01-01T08:00:00Z","plannedEnd":"2030-01-01T20:00:00Z"}
                """.formatted(shipmentId, driverId, vehicleId);
        Res assigned = call("POST", "/api/v1/assignments", a, assign);
        assertEquals(201, assigned.status(), assigned.body());
        // an identical retry is idempotent; a conflicting one is rejected
        assertEquals(201, call("POST", "/api/v1/assignments", a, assign).status());
        assertEquals(409, call("POST", "/api/v1/assignments", a, assign.replace("20:00", "21:00")).status());

        // --- driver progress: invalid transition rejected, valid ones accepted, retries safe
        assertEquals(422, call("POST", "/api/v1/shipments/" + shipmentId + "/status-updates", a,
                "{\"status\":\"DELIVERED\"}").status());
        for (String s : new String[] {"PICKED_UP", "IN_TRANSIT", "IN_TRANSIT", "DELIVERED"}) {
            Res r = call("POST", "/api/v1/shipments/" + shipmentId + "/status-updates", a, "{\"status\":\"" + s + "\"}");
            assertEquals(200, r.status(), r.body());
        }
        Res tracking = call("GET", "/api/v1/shipments/" + shipmentId + "/tracking", a, null);
        assertEquals(200, tracking.status());
        assertEquals("DELIVERED", tracking.field("status"));

        // --- billing
        Res invoice = call("POST", "/api/v1/invoices", a,
                "{\"shipmentId\":\"" + shipmentId + "\",\"amount\":1200.50,\"currency\":\"dzd\"}");
        assertEquals(201, invoice.status(), invoice.body());
        assertEquals(409, call("POST", "/api/v1/invoices", a,
                "{\"shipmentId\":\"" + shipmentId + "\",\"amount\":10,\"currency\":\"DZD\"}").status());
        assertEquals(200, call("PATCH", "/api/v1/invoices/" + invoice.field("id") + "/payment-status", a,
                "{\"paymentStatus\":\"PAID\"}").status());

        // --- invoice export: both formats, tenant isolation, unknown format
        String invoiceId = invoice.field("id");
        Bin pdf = download("/api/v1/export/invoices/" + invoiceId, a);
        assertEquals(200, pdf.status());
        assertTrue(pdf.contentType().startsWith("application/pdf"), pdf.contentType());
        assertEquals("%PDF-", new String(pdf.body(), 0, 5, StandardCharsets.US_ASCII));
        assertTrue(pdf.disposition().contains(".pdf"), pdf.disposition());

        Bin csv = download("/api/v1/export/invoices/" + invoiceId + "?format=csv", a);
        assertEquals(200, csv.status());
        assertTrue(csv.contentType().startsWith("text/csv"), csv.contentType());
        String csvText = new String(csv.body(), StandardCharsets.UTF_8);
        assertTrue(csvText.startsWith("Invoice Number,"), csvText);
        assertTrue(csvText.contains(invoice.field("invoiceNumber")), csvText);
        assertTrue(csv.disposition().contains(".csv"), csv.disposition());

        assertEquals(404, download("/api/v1/export/invoices/" + invoiceId, b).status(), "other tenant");
        assertEquals(400, download("/api/v1/export/invoices/" + invoiceId + "?format=xml", a).status(), "unknown format");

        // --- analytics
        assertEquals(200, call("GET", "/api/v1/analytics/shipments", a, null).status());
        assertEquals(200, call("GET", "/api/v1/analytics/fleet-utilization", a, null).status());
    }
}
