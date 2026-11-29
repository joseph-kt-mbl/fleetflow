package com.fleetflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
 * Two requests fired at the same instant. Verifies that row locks and unique constraints give exactly one winner:
 * no double-booked driver or vehicle, no double assignment, no double invoice, no double use of a refresh token.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrencyTest {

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

    /** Runs both calls at (almost) exactly the same moment and returns both results. */
    List<Res> race(Callable<Res> first, Callable<Res> second) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);
            Future<Res> a = pool.submit(() -> { ready.countDown(); go.await(); return first.call(); });
            Future<Res> b = pool.submit(() -> { ready.countDown(); go.await(); return second.call(); });
            ready.await();
            go.countDown();
            return List.of(a.get(60, TimeUnit.SECONDS), b.get(60, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    static List<Integer> statuses(List<Res> results) {
        return results.stream().map(Res::status).sorted().toList();
    }

    static String describe(List<Res> results) {
        return results.stream().map(r -> r.status() + " " + r.body()).toList().toString();
    }

    // ---------------------------------------------------------------- setup helpers
    String register() throws Exception {
        String email = "conc-" + UUID.randomUUID() + "@example.com";
        Res r = call("POST", "/api/v1/auth/register-company", null, """
                {"companyName":"Concurrency Co","ownerName":"Owner","ownerEmail":"%s","password":"a-long-password-1"}
                """.formatted(email));
        assertEquals(201, r.status(), r.body());
        return r.field("accessToken");
    }

    String vehicle(String token) throws Exception {
        Res r = call("POST", "/api/v1/vehicles", token, """
                {"registrationNumber":"V%s","make":"Volvo","model":"FH","type":"TRUCK","capacityKg":5000}
                """.formatted(UUID.randomUUID().toString().substring(0, 8)));
        assertEquals(201, r.status(), r.body());
        return r.field("id");
    }

    String driver(String token) throws Exception {
        Res r = call("POST", "/api/v1/drivers", token, """
                {"firstName":"Ann","lastName":"Driver","licenseNumber":"L%s","licenseExpiry":"2099-01-01"}
                """.formatted(UUID.randomUUID().toString().substring(0, 8)));
        assertEquals(201, r.status(), r.body());
        return r.field("id");
    }

    String customer(String token) throws Exception {
        Res r = call("POST", "/api/v1/customers", token,  "{\"name\":\"Other\",\"contactName\":\"Jane Doe\"}");
        assertEquals(201, r.status(), r.body());
        return r.field("id");
    }

    String shipment(String token, String customerId) throws Exception {
        Res r = call("POST", "/api/v1/shipments", token, """
                {"customerId":"%s","pickup":{"address":"1 Main St","city":"Algiers","country":"DZ"},
                 "destination":{"address":"9 Port Rd","city":"Oran","country":"DZ"},
                 "cargoDescription":"Pallets","weightKg":800,
                 "requestedPickupAt":"2030-01-01T08:00:00Z","requestedDeliveryBy":"2030-01-02T08:00:00Z"}
                """.formatted(customerId));
        assertEquals(201, r.status(), r.body());
        return r.field("id");
    }

    String assignJson(String shipmentId, String driverId, String vehicleId, int dayOffset) {
        String day = LocalDate.of(2031, 1, 1).plusDays(dayOffset).toString();
        return """
                {"shipmentId":"%s","driverId":"%s","vehicleId":"%s",
                 "plannedStart":"%sT08:00:00Z","plannedEnd":"%sT20:00:00Z"}
                """.formatted(shipmentId, driverId, vehicleId, day, day);
    }

    // ---------------------------------------------------------------- tests
    @Test
    void sameDriverAndVehicleAtTheSameTime_exactlyOneAssignmentWins() throws Exception {
        String token = register();
        String customer = customer(token);
        String driver = driver(token);
        String vehicle = vehicle(token);
        for (int round = 1; round <= 5; round++) {
            String shipmentA = shipment(token, customer);
            String shipmentB = shipment(token, customer);
            final int day = round; // a different day each round, so earlier rounds never interfere
            List<Res> results = race(
                    () -> call("POST", "/api/v1/assignments", token, assignJson(shipmentA, driver, vehicle, day)),
                    () -> call("POST", "/api/v1/assignments", token, assignJson(shipmentB, driver, vehicle, day)));
            assertEquals(List.of(201, 409), statuses(results), "round " + round + ": " + describe(results));
        }
    }

    @Test
    void sameShipmentWithTwoDifferentCrews_exactlyOneWins() throws Exception {
        String token = register();
        String customer = customer(token);
        String shipment = shipment(token, customer);
        String driver1 = driver(token);
        String vehicle1 = vehicle(token);
        String driver2 = driver(token);
        String vehicle2 = vehicle(token);
        List<Res> results = race(
                () -> call("POST", "/api/v1/assignments", token, assignJson(shipment, driver1, vehicle1, 1)),
                () -> call("POST", "/api/v1/assignments", token, assignJson(shipment, driver2, vehicle2, 1)));
        assertEquals(List.of(201, 409), statuses(results), describe(results));
    }

    @Test
    void identicalAssignmentRequestsAtTheSameTime_createOnlyOneAssignment() throws Exception {
        String token = register();
        String customer = customer(token);
        String shipment = shipment(token, customer);
        String driver = driver(token);
        String vehicle = vehicle(token);
        String body = assignJson(shipment, driver, vehicle, 1);
        List<Res> results = race(
                () -> call("POST", "/api/v1/assignments", token, body),
                () -> call("POST", "/api/v1/assignments", token, body));
        assertEquals(List.of(201, 201), statuses(results), describe(results));
        assertEquals(results.get(0).field("id"), results.get(1).field("id"), "both calls must return the same assignment");
        Res all = call("GET", "/api/v1/assignments", token, null);
        assertEquals(200, all.status());
        assertEquals(1, Pattern.compile("\"totalElements\"\\s*:\\s*1\\b").matcher(all.body()).results().count(), all.body());
    }

    @Test
    void twoInvoicesForTheSameShipmentAtTheSameTime_exactlyOneIsIssued() throws Exception {
        String token = register();
        String customer = customer(token);
        String shipment = shipment(token, customer);
        String driver = driver(token);
        String vehicle = vehicle(token);
        assertEquals(201, call("POST", "/api/v1/assignments", token, assignJson(shipment, driver, vehicle, 1)).status());
        for (String status : new String[] {"PICKED_UP", "IN_TRANSIT", "DELIVERED"}) {
            assertEquals(200, call("POST", "/api/v1/shipments/" + shipment + "/status-updates", token,
                    "{\"status\":\"" + status + "\"}").status());
        }
        String body = "{\"shipmentId\":\"" + shipment + "\",\"amount\":100,\"currency\":\"DZD\"}";
        List<Res> results = race(
                () -> call("POST", "/api/v1/invoices", token, body),
                () -> call("POST", "/api/v1/invoices", token, body));
        assertEquals(List.of(201, 409), statuses(results), describe(results));
    }

    @Test
    void sameRefreshTokenUsedTwiceAtTheSameTime_oneWinsAndTheSessionSurvives() throws Exception {
        String email = "conc-" + UUID.randomUUID() + "@example.com";
        Res reg = call("POST", "/api/v1/auth/register-company", null, """
                {"companyName":"Refresh Race Co","ownerName":"Owner","ownerEmail":"%s","password":"a-long-password-1"}
                """.formatted(email));
        assertEquals(201, reg.status(), reg.body());
        String refreshToken = reg.field("refreshToken");
        assertNotNull(refreshToken);
        String body = "{\"refreshToken\":\"" + refreshToken + "\"}";

        List<Res> results = race(
                () -> call("POST", "/api/v1/auth/refresh", null, body),
                () -> call("POST", "/api/v1/auth/refresh", null, body));
        assertEquals(List.of(200, 401), statuses(results), describe(results));

        // the loser was only rejected (grace window), the session is intact and the winner's new token works
        Res winner = results.get(0).status() == 200 ? results.get(0) : results.get(1);
        String newRefresh = winner.field("refreshToken");
        assertNotNull(newRefresh);
        assertEquals(200, call("POST", "/api/v1/auth/refresh", null,
                "{\"refreshToken\":\"" + newRefresh + "\"}").status());
        assertEquals(200, call("GET", "/api/v1/me", winner.field("accessToken"), null).status());
    }
}
