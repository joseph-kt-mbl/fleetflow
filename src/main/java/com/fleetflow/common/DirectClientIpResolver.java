package com.fleetflow.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Direct-connection strategy: the TCP peer is the client. Forwarded headers are ignored because
 * clients can forge them when there is no trusted proxy boundary.
 */
@Component
@ConditionalOnProperty(prefix = "fleetflow.rate-limit.client-ip", name = "strategy", havingValue = "direct", matchIfMissing = true)
public class DirectClientIpResolver implements ClientIpResolver {

    @Override
    public String resolve(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        if (remote == null || remote.isBlank()) {
            throw new ClientIpResolutionException("Client IP is unavailable");
        }
        return remote.trim();
    }
}
