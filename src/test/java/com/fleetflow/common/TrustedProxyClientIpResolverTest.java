package com.fleetflow.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class TrustedProxyClientIpResolverTest {

    @Test
    void doesNotTrustForwardedHeadersFromUntrustedSource() {
        TrustedProxyClientIpResolver resolver = new TrustedProxyClientIpResolver(
                new ClientIpProperties("trusted-proxy", List.of("10.0.0.0/8")));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.50"); // not a trusted proxy
        request.addHeader("X-Forwarded-For", "198.51.100.99");
        request.addHeader("X-Real-IP", "198.51.100.99");

        ClientIpResolutionException ex = assertThrows(ClientIpResolutionException.class, () -> resolver.resolve(request));
        assertTrue(ex.getMessage().contains("trusted proxy"));
    }

    @Test
    void resolvesClientIpFromForwardedChainAtTrustedProxyBoundary() {
        TrustedProxyClientIpResolver resolver = new TrustedProxyClientIpResolver(
                new ClientIpProperties("trusted-proxy", List.of("10.0.0.1")));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "198.51.100.99, 10.0.0.1");

        assertEquals("198.51.100.99", resolver.resolve(request));
    }

    @Test
    void usesXRealIpOnlyWhenPeerIsTrustedProxy() {
        TrustedProxyClientIpResolver resolver = new TrustedProxyClientIpResolver(
                new ClientIpProperties("trusted-proxy", List.of("10.0.0.1")));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Real-IP", "198.51.100.77");

        assertEquals("198.51.100.77", resolver.resolve(request));
    }

    @Test
    void failsWhenTrustedProxyConfigIsMissing() {
        assertThrows(IllegalStateException.class,
                () -> new TrustedProxyClientIpResolver(new ClientIpProperties("trusted-proxy", List.of())));
    }

    @Test
    void failsWhenForwardedDataIsMissingFromTrustedProxy() {
        TrustedProxyClientIpResolver resolver = new TrustedProxyClientIpResolver(
                new ClientIpProperties("trusted-proxy", List.of("10.0.0.1")));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");

        assertThrows(ClientIpResolutionException.class, () -> resolver.resolve(request));
    }

    @Test
    void failsOnInvalidTrustedProxyConfig() {
        assertThrows(IllegalStateException.class,
                () -> new TrustedProxyClientIpResolver(new ClientIpProperties("trusted-proxy", List.of("not-an-ip"))));
    }
}
