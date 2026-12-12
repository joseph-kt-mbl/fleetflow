package com.fleetflow.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import org.slf4j.MDC;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Narrow rate limit for abuse-prone public endpoints (login/refresh/password reset/registration/invitation accept).
 * Runs after CorrelationIdFilter so error responses include the correlation id.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RateLimitFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    private final RateLimitService rateLimits;
    private final ClientIpResolver clientIpResolver;

    public RateLimitFilter(RateLimitService rateLimits, ClientIpResolver clientIpResolver) {
        this.rateLimits = rateLimits;
        this.clientIpResolver = clientIpResolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!rateLimits.isEnabled() || !"POST".equalsIgnoreCase(request.getMethod()) && !"GET".equalsIgnoreCase(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }
        String path = request.getRequestURI();
        String bucket = bucketFor(request.getMethod(), path);
        if (bucket == null) {
            chain.doFilter(request, response);
            return;
        }
        String clientIp;
        try {
            clientIp = clientIpResolver.resolve(request);
        } catch (ClientIpResolutionException e) {
            log.warn("Rejecting rate-limited request: {}", e.getMessage());
            rejectIpUnavailable(response);
            return;
        }
        int max = maxFor(bucket);
        long retryAfter;
        try {
            retryAfter = rateLimits.tryConsume(bucket, clientIp, max);
        } catch (RateLimitUnavailableException e) {
            log.warn("Rate limit storage unavailable; rejecting request to protected endpoint");
            rejectStoreUnavailable(response);
            return;
        }
        if (retryAfter > 0) {
            rejectRateLimited(response, retryAfter);
            return;
        }
        chain.doFilter(request, response);
    }

    private String bucketFor(String method, String path) {
        if (path == null) return null;
        if ("POST".equalsIgnoreCase(method)) {
            return switch (path) {
                case "/api/v1/auth/login" -> "login";
                case "/api/v1/auth/refresh" -> "refresh";
                case "/api/v1/auth/forgot-password" -> "forgot-password";
                case "/api/v1/auth/reset-password" -> "reset-password";
                case "/api/v1/auth/register-company" -> "register";
                case "/api/v1/auth/resend-verification" -> "resend-verification";
                case "/api/v1/auth/verify-email" -> "verify-email";
                case "/api/v1/auth/oauth/exchange" -> "oauth-exchange";
                case "/api/v1/auth/oauth/register-company" -> "oauth-register";
                case "/api/v1/invitations/accept" -> "invitation-accept";
                case "/api/v1/invitations/decline" -> "invitation-decline";
                default -> null;
            };
        }
        if ("GET".equalsIgnoreCase(method)) {
            return switch (path) {
                case "/api/v1/auth/oauth/registration-details" -> "oauth-registration-details";
                default -> null;
            };
        }
        return null;
    }

    private int maxFor(String bucket) {
        RateLimitProperties p = rateLimits.props();
        return switch (bucket) {
            case "login" -> p.loginMax();
            case "refresh" -> p.refreshMax();
            case "forgot-password" -> p.forgotPasswordMax();
            case "reset-password" -> p.resetPasswordMax();
            case "register", "oauth-register" -> p.registerMax();
            case "resend-verification", "verify-email" -> p.verificationMax();
            case "invitation-accept", "invitation-decline" -> p.invitationMax();
            case "oauth-exchange", "oauth-registration-details" -> p.oauthMax();
            default -> p.loginMax();
        };
    }

    private static void rejectRateLimited(HttpServletResponse response, long retryAfterSeconds) throws IOException {
        response.setStatus(429);
        response.setContentType("application/json");
        response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        writeError(response, "RATE_LIMIT_EXCEEDED", "Too many requests; try again later.");
    }

    private static void rejectIpUnavailable(HttpServletResponse response) throws IOException {
        response.setStatus(400);
        response.setContentType("application/json");
        writeError(response, "CLIENT_IP_UNAVAILABLE", "Client IP could not be determined");
    }

    private static void rejectStoreUnavailable(HttpServletResponse response) throws IOException {
        response.setStatus(503);
        response.setContentType("application/json");
        response.setHeader("Retry-After", "5");
        writeError(response, "RATE_LIMIT_UNAVAILABLE", "Rate limiting is temporarily unavailable; try again later.");
    }

    private static void writeError(HttpServletResponse response, String code, String message) throws IOException {
        String cid = MDC.get("correlationId");
        String body = "{\"code\":\"" + code + "\",\"message\":\"" + message + "\","
                + "\"correlationId\":" + json(cid) + ",\"timestamp\":\"" + Instant.now() + "\",\"details\":[]}";
        response.getWriter().write(body);
    }

    private static String json(String value) {
        if (value == null) return "null";
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
