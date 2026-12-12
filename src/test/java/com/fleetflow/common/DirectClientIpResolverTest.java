package com.fleetflow.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class DirectClientIpResolverTest {

    private final DirectClientIpResolver resolver = new DirectClientIpResolver();

    @Test
    void returnsRemoteAddr() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.10");

        assertEquals("203.0.113.10", resolver.resolve(request));
    }

    @Test
    void ignoresForgedForwardedFor() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.10");
        request.addHeader("X-Forwarded-For", "198.51.100.99");

        assertEquals("203.0.113.10", resolver.resolve(request));
    }

    @Test
    void ignoresForgedXRealIp() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.10");
        request.addHeader("X-Real-IP", "198.51.100.99");

        assertEquals("203.0.113.10", resolver.resolve(request));
    }

    @Test
    void rejectsNullRemoteAddr() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(null);

        assertThrows(ClientIpResolutionException.class, () -> resolver.resolve(request));
    }

    @Test
    void rejectsBlankRemoteAddr() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("   ");

        assertThrows(ClientIpResolutionException.class, () -> resolver.resolve(request));
    }
}
