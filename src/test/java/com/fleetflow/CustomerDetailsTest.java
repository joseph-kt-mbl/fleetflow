package com.fleetflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

/** Customer contacts (FR-CUS-02), saved addresses (FR-CUS-03) and the snapshot link to shipments. */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CustomerDetailsTest {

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
        String email = "cust-" + UUID.randomUUID() + "@example.com";
        Res r = call("POST", "/api/v1/auth/register-company", null, """
                {"companyName":"Customers Co","ownerName":"Owner","ownerEmail":"%s","password":"a-long-password-1"}
                """.formatted(email));
        assertEquals(201, r.status(), r.body());
        return r.field("accessToken");
    }

    @Test
    void contactsAddressesAndShipmentSnapshot() throws Exception {
        String a = register();
        String b = register();
        Res customer = call("POST", "/api/v1/customers", a, "{\"name\":\"Acme\",\"contactName\":\"John Doe\",\"jobTitle\":\"Manager\",\"email\":\"john@acme.com\",\"phone\":\"+213555123456\",\"userId\":null}");
        assertEquals(201, customer.status(), customer.body());
        String cid = customer.field("id");
        String base = "/api/v1/customers/" + cid;

        // ---- contacts: the first one is primary, a new primary demotes the old one
        Res c1 = call("POST", base + "/contacts", a, "{\"name\":\"Ali\",\"jobTitle\":\"Buyer\",\"email\":\"ali@acme.test\"}");
        assertEquals(201, c1.status(), c1.body());
        assertTrue(c1.has("\"primary\":false"), c1.body());
        Res c2 = call("POST", base + "/contacts", a, "{\"name\":\"Bea\",\"primary\":false}");
        assertEquals(201, c2.status(), c2.body());
        assertTrue(c2.has("\"primary\":false"), c2.body());
        assertEquals(200, call("PATCH", base + "/contacts/" + c2.field("id"), a, "{\"primary\":true}").status());
        Res list = call("GET", base + "/contacts", a, null);
        assertEquals(200, list.status());
        assertEquals(1, Pattern.compile("\"primary\":true").matcher(list.body()).results().count(), list.body());
        assertEquals(422, call("PATCH", base + "/contacts/" + c2.field("id"), a, "{\"primary\":false}").status());
        assertEquals(204, call("DELETE", base + "/contacts/" + c2.field("id"), a, null).status());
        assertTrue(call("GET", base + "/contacts", a, null).has("\"primary\":true"), "the remaining contact is promoted");
        assertEquals(400, call("POST", base + "/contacts", a, "{\"name\":\"\"}").status());
        assertEquals(400, call("POST", base + "/contacts", a, "{\"name\":\"X\",\"email\":\"not-an-email\"}").status());

        // ---- tenant isolation
        assertEquals(404, call("GET", base + "/contacts", b, null).status());
        assertEquals(404, call("PATCH", base + "/contacts/" + c1.field("id"), b, "{\"name\":\"Hacked\"}").status());
        assertEquals(404, call("DELETE", base + "/contacts/" + c1.field("id"), b, null).status());

        // ---- addresses
        Res pickup = call("POST", base + "/addresses", a,
                "{\"label\":\"Warehouse\",\"purpose\":\"PICKUP\",\"address\":\"1 Main St\",\"city\":\"Algiers\",\"country\":\"DZ\"}");
        assertEquals(201, pickup.status(), pickup.body());
        Res delivery = call("POST", base + "/addresses", a,
                "{\"label\":\"Shop\",\"purpose\":\"DELIVERY\",\"address\":\"9 Port Rd\",\"city\":\"Oran\",\"country\":\"DZ\"}");
        assertEquals(201, delivery.status(), delivery.body());
        assertEquals(404, call("GET", base + "/addresses", b, null).status());
        assertEquals(400, call("POST", base + "/addresses", a, "{\"label\":\"x\",\"address\":\"y\",\"city\":\"z\",\"country\":\"DZ\"}").status());

        String shipmentJson = """
                {"customerId":"%s","pickupAddressId":"%s","destinationAddressId":"%s",
                 "cargoDescription":"Pallets","weightKg":500,
                 "requestedPickupAt":"2030-01-01T08:00:00Z","requestedDeliveryBy":"2030-01-02T08:00:00Z"}
                """;
        Res s1 = call("POST", "/api/v1/shipments", a, shipmentJson.formatted(cid, pickup.field("id"), delivery.field("id")));
        assertEquals(201, s1.status(), s1.body());
        assertTrue(s1.has("1 Main St") && s1.has("9 Port Rd"), "address text is copied into the shipment: " + s1.body());
        assertEquals(pickup.field("id"), s1.field("pickupAddressId"));

        // ---- snapshot: editing or archiving the saved address does not change the shipment
        assertEquals(200, call("PATCH", base + "/addresses/" + pickup.field("id"), a, "{\"address\":\"77 New Street\"}").status());
        Res again = call("GET", "/api/v1/shipments/" + s1.field("id"), a, null);
        assertTrue(again.has("1 Main St") && !again.has("77 New Street"), "shipment keeps its snapshot: " + again.body());

        // ---- rules for using saved addresses
        assertEquals(422, call("POST", "/api/v1/shipments", a,
                shipmentJson.formatted(cid, delivery.field("id"), delivery.field("id"))).status(), "a DELIVERY address cannot be a pickup");
        Res other = call("POST", "/api/v1/customers", a,
                "{\"name\":\"Other\",\"contactName\":\"Jane Doe\"}");
        assertEquals(404, call("POST", "/api/v1/shipments", a,
                shipmentJson.formatted(other.field("id"), pickup.field("id"), delivery.field("id"))).status(), "another customer's address");
        assertEquals(404, call("POST", "/api/v1/shipments", b,
                shipmentJson.formatted(cid, pickup.field("id"), delivery.field("id"))).status(), "another company's customer");
        assertEquals(422, call("POST", "/api/v1/shipments", a, """
                {"customerId":"%s","cargoDescription":"x","requestedPickupAt":"2030-01-01T08:00:00Z","requestedDeliveryBy":"2030-01-02T08:00:00Z"}
                """.formatted(cid)).status(), "neither pickup nor pickupAddressId");
        assertEquals(422, call("POST", "/api/v1/shipments", a, """
                {"customerId":"%s","pickupAddressId":"%s","pickup":{"address":"a","city":"b","country":"c"},
                 "destinationAddressId":"%s","cargoDescription":"x",
                 "requestedPickupAt":"2030-01-01T08:00:00Z","requestedDeliveryBy":"2030-01-02T08:00:00Z"}
                """.formatted(cid, pickup.field("id"), delivery.field("id"))).status(), "both forms at once");

        // ---- editing a shipment: explicit place clears the link, saved id re-copies it
        String sid = s1.field("id");
        Res manual = call("PATCH", "/api/v1/shipments/" + sid, a,
                "{\"pickup\":{\"address\":\"5 Manual Rd\",\"city\":\"Blida\",\"country\":\"DZ\"}}");
        assertEquals(200, manual.status(), manual.body());
        assertTrue(manual.has("\"pickupAddressId\":null"), "an explicit place clears the link: " + manual.body());
        Res recopy = call("PATCH", "/api/v1/shipments/" + sid, a, "{\"pickupAddressId\":\"" + pickup.field("id") + "\"}");
        assertEquals(200, recopy.status(), recopy.body());
        assertTrue(recopy.has("77 New Street"), "re-copied the CURRENT saved address: " + recopy.body());

        // ---- archived addresses
        assertEquals(204, call("DELETE", base + "/addresses/" + delivery.field("id"), a, null).status());
        assertFalse(call("GET", base + "/addresses", a, null).has("Shop"));
        assertTrue(call("GET", base + "/addresses?includeArchived=true", a, null).has("Shop"));
        assertEquals(422, call("POST", "/api/v1/shipments", a,
                shipmentJson.formatted(cid, pickup.field("id"), delivery.field("id"))).status(), "archived address");

        // ---- backwards compatible: explicit places still work
        Res plain = call("POST", "/api/v1/shipments", a, """
                {"customerId":"%s","pickup":{"address":"a","city":"b","country":"c"},
                 "destination":{"address":"d","city":"e","country":"f"},"cargoDescription":"x",
                 "requestedPickupAt":"2030-01-01T08:00:00Z","requestedDeliveryBy":"2030-01-02T08:00:00Z"}
                """.formatted(cid));
        assertEquals(201, plain.status(), plain.body());
        assertNotNull(plain.field("id"));
        assertNotEquals(sid, plain.field("id"));
    }
}
