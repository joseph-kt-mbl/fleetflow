package com.fleetflow.common;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Trusted-proxy strategy for deployments behind Nginx (or another reverse proxy).
 *
 * <p>Security assumptions / required proxy behavior:
 * <ul>
 *   <li>Spring Boot is NOT directly reachable from the public internet; only the trusted proxy may connect.</li>
 *   <li>The proxy overwrites/sanitizes forwarding headers (X-Forwarded-For / X-Real-IP) using the real downstream
 *       connection and does not pass through client-supplied values.</li>
 *   <li>{@code fleetflow.rate-limit.client-ip.trusted-proxies} contains only the proxy/LB addresses or CIDRs.</li>
 *   <li>Forwarded headers are trusted only when the TCP peer ({@code remoteAddr}) is a trusted proxy.</li>
 *   <li>Users behind the same public NAT share one IP; this resolver cannot distinguish them.</li>
 * </ul>
 *
 * <p>Fail-safe: missing/invalid trusted-proxy config, untrusted peers, or missing/invalid forwarded data
 * cause resolution to fail so rate limiting does not run on an attacker-controlled value.
 */
@Component
@ConditionalOnProperty(prefix = "fleetflow.rate-limit.client-ip", name = "strategy", havingValue = "trusted-proxy")
public class TrustedProxyClientIpResolver implements ClientIpResolver {

    private final List<Cidr> trustedNetworks;

    public TrustedProxyClientIpResolver(ClientIpProperties props) {
        this.trustedNetworks = parseTrustedProxies(props.trustedProxies());
        if (this.trustedNetworks.isEmpty()) {
            throw new IllegalStateException("fleetflow.rate-limit.client-ip.trusted-proxies must be configured when strategy=trusted-proxy");
        }
    }

    @Override
    public String resolve(HttpServletRequest request) {
        InetAddress remote = parseIp(request.getRemoteAddr(), "Remote address is unavailable");
        if (!isTrustedProxy(remote)) {
            throw new ClientIpResolutionException("Request did not come from a trusted proxy");
        }

        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            String client = resolveFromForwardedFor(xff);
            if (client != null) return client;
        }

        String xRealIp = request.getHeader("X-Real-IP");
        if (xRealIp != null && !xRealIp.isBlank()) {
            InetAddress ip = parseIp(xRealIp.trim(), "X-Real-IP is invalid");
            if (!isTrustedProxy(ip)) {
                return ip.getHostAddress();
            }
        }

        throw new ClientIpResolutionException("Client IP could not be determined from trusted forwarded headers");
    }

    private String resolveFromForwardedFor(String xff) {
        List<String> hops = new ArrayList<>();
        for (String part : xff.split(",")) {
            String value = part.trim();
            if (!value.isEmpty()) hops.add(value);
        }
        // Walk right-to-left: remove trusted proxy hops and return the first non-trusted client hop.
        for (int i = hops.size() - 1; i >= 0; i--) {
            InetAddress hop = parseIp(hops.get(i), "X-Forwarded-For contains an invalid IP");
            if (!isTrustedProxy(hop)) {
                return hop.getHostAddress();
            }
        }
        return null;
    }

    private boolean isTrustedProxy(InetAddress address) {
        for (Cidr network : trustedNetworks) {
            if (network.contains(address)) return true;
        }
        return false;
    }

    private static List<Cidr> parseTrustedProxies(List<String> configured) {
        if (configured == null || configured.isEmpty()) return List.of();
        List<Cidr> result = new ArrayList<>();
        for (String entry : configured) {
            if (entry == null || entry.isBlank()) continue;
            result.add(Cidr.parse(entry.trim()));
        }
        return List.copyOf(result);
    }

    private static InetAddress parseIp(String value, String errorMessage) {
        if (value == null || value.isBlank()) {
            throw new ClientIpResolutionException(errorMessage);
        }
        String ip = value.trim();
        // strip optional IPv6 brackets and port is not expected here; reject obvious garbage
        if (ip.startsWith("[") && ip.endsWith("]")) {
            ip = ip.substring(1, ip.length() - 1);
        }
        try {
            // InetAddress.getByName would do DNS for hostnames; allow only numeric literals.
            if (!isNumericIpLiteral(ip)) {
                throw new ClientIpResolutionException(errorMessage);
            }
            return InetAddress.getByName(ip);
        } catch (UnknownHostException e) {
            throw new ClientIpResolutionException(errorMessage);
        }
    }

    private static boolean isNumericIpLiteral(String value) {
        if (value.indexOf(':') >= 0) return true; // IPv6 literal (validated by InetAddress)
        // IPv4: four decimal octets
        String[] parts = value.split("\\.");
        if (parts.length != 4) return false;
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3) return false;
            for (int i = 0; i < part.length(); i++) {
                if (!Character.isDigit(part.charAt(i))) return false;
            }
            int n = Integer.parseInt(part);
            if (n < 0 || n > 255) return false;
        }
        return true;
    }

    private static final class Cidr {
        private final byte[] network;
        private final int prefixLength;

        private Cidr(byte[] network, int prefixLength) {
            this.network = network;
            this.prefixLength = prefixLength;
        }

        static Cidr parse(String value) {
            String ipPart = value;
            int prefix = -1;
            int slash = value.indexOf('/');
            if (slash >= 0) {
                ipPart = value.substring(0, slash).trim();
                String prefixPart = value.substring(slash + 1).trim();
                try {
                    prefix = Integer.parseInt(prefixPart);
                } catch (NumberFormatException e) {
                    throw new IllegalStateException("Invalid trusted proxy CIDR: " + value);
                }
            }
            InetAddress address = parseLiteralForConfig(ipPart, value);
            byte[] bytes = address.getAddress();
            int maxPrefix = bytes.length * 8;
            if (prefix < 0) prefix = maxPrefix;
            if (prefix < 0 || prefix > maxPrefix) {
                throw new IllegalStateException("Invalid trusted proxy CIDR prefix: " + value);
            }
            byte[] masked = new byte[bytes.length];
            int fullBytes = prefix / 8;
            int remainingBits = prefix % 8;
            for (int i = 0; i < fullBytes; i++) masked[i] = bytes[i];
            if (remainingBits > 0 && fullBytes < bytes.length) {
                int mask = 0xFF << (8 - remainingBits);
                masked[fullBytes] = (byte) (bytes[fullBytes] & mask);
            }
            return new Cidr(masked, prefix);
        }

        boolean contains(InetAddress address) {
            byte[] bytes = address.getAddress();
            if (bytes.length != network.length) return false;
            int fullBytes = prefixLength / 8;
            int remainingBits = prefixLength % 8;
            for (int i = 0; i < fullBytes; i++) {
                if (bytes[i] != network[i]) return false;
            }
            if (remainingBits == 0) return true;
            int mask = 0xFF << (8 - remainingBits);
            return (bytes[fullBytes] & mask) == (network[fullBytes] & mask);
        }

        private static InetAddress parseLiteralForConfig(String ip, String original) {
            if (ip == null || ip.isBlank() || !isNumericIpLiteral(ip.trim())) {
                throw new IllegalStateException("Invalid trusted proxy IP: " + original);
            }
            try {
                return InetAddress.getByName(ip.trim());
            } catch (UnknownHostException e) {
                throw new IllegalStateException("Invalid trusted proxy IP: " + original);
            }
        }
    }
}
