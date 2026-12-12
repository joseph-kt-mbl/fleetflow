package com.fleetflow.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.servlet.ServletException;
import java.io.IOException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RateLimitFilterTest {

    @Test
    void rejectsRequestWhenClientIpCannotBeResolved() throws ServletException, IOException {
        RateLimitProperties props = new RateLimitProperties(true, Duration.ofMinutes(1),
                10, 30, 5, 10, 10, 10, 20, 20);
        RateLimitService rateLimitService = new RateLimitService(props, fixedStore(1));
        ClientIpResolver resolver = request -> { throw new ClientIpResolutionException("no ip"); };
        RateLimitFilter filter = new RateLimitFilter(rateLimitService, resolver);

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(400, response.getStatus());
        assertTrue(response.getContentAsString().contains("CLIENT_IP_UNAVAILABLE"));
        assertEquals(null, chain.getRequest(), "request must not pass through when IP resolution fails");
    }

    @Test
    void allowsRequestWhenIpIsResolvedAndWithinLimit() throws ServletException, IOException {
        RateLimitProperties props = new RateLimitProperties(true, Duration.ofMinutes(1),
                10, 30, 5, 10, 10, 10, 20, 20);
        RateLimitService rateLimitService = new RateLimitService(props, fixedStore(1));
        ClientIpResolver resolver = request -> "203.0.113.10";
        RateLimitFilter filter = new RateLimitFilter(rateLimitService, resolver);

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertFalse(response.getContentAsString().contains("CLIENT_IP_UNAVAILABLE"));
        assertTrue(chain.getRequest() != null, "request should pass through when IP resolves");
    }

    @Test
    void rejectsRequestWhenRateLimitStoreIsUnavailable() throws ServletException, IOException {
        RateLimitProperties props = new RateLimitProperties(true, Duration.ofMinutes(1),
                10, 30, 5, 10, 10, 10, 20, 20);
        RateLimitStore failingStore = (bucket, identity, windowStartEpochSec, ttlSeconds) -> {
            throw new RateLimitUnavailableException("redis down", new RuntimeException("boom"));
        };
        RateLimitService rateLimitService = new RateLimitService(props, failingStore);
        ClientIpResolver resolver = request -> "203.0.113.10";
        RateLimitFilter filter = new RateLimitFilter(rateLimitService, resolver);

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(503, response.getStatus());
        assertTrue(response.getContentAsString().contains("RATE_LIMIT_UNAVAILABLE"));
        assertEquals("5", response.getHeader("Retry-After"));
        assertEquals(null, chain.getRequest(), "request must not pass through when store is unavailable");
    }

    private static RateLimitStore fixedStore(long count) {
        return (bucket, identity, windowStartEpochSec, ttlSeconds) -> new RateLimitStore.Consumption(count, ttlSeconds);
    }
}
