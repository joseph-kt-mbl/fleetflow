package com.fleetflow.common;

import java.io.IOException;
import java.time.Instant;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Narrow rate limit for abuse-prone public endpoints (login/refresh/password reset/registration/invitation accept).
 * Runs after CorrelationIdFilter so error responses include the correlation id.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RateLimitFilter extends OncePerRequestFilter {
    private final RateLimitService rateLimits;

    public RateLimitFilter(RateLimitService rateLimits) {
        this.rateLimits = rateLimits;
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
        int max = maxFor(bucket);
        String clientIp = clientIp(request, response);
        if (clientIp == null) {
            return;
        }
        long retryAfter = rateLimits.tryConsume(bucket, clientIp, max);
        if (retryAfter > 0) {
            reject(response, retryAfter);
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

    // private static String clientIp(HttpServletRequest request) {
    //     // String forwarded = request.getHeader("X-Forwarded-For");
    //     // if (forwarded != null && !forwarded.isBlank()) {
    //     //     String first = forwarded.split(",")[0].trim();
    //     //     if (!first.isEmpty()) return first;
    //     // }
    //     // String realIp = request.getHeader("X-Real-IP");
    //     // if (realIp != null && !realIp.isBlank()) return realIp.trim();
    //     return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    // }
    private static String clientIp(HttpServletRequest request,
                               HttpServletResponse response) throws IOException {
        String ip = request.getRemoteAddr();

        if (ip == null || ip.isBlank()) {
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setContentType("application/json");
            response.getWriter().write(
                    "{\"message\":\"Unable to determine client IP\"}"
            );
            return null;
        }

        return ip;
    }

    private static void reject(HttpServletResponse response, long retryAfterSeconds) throws IOException {
        response.setStatus(429);
        response.setContentType("application/json");
        response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        String cid = MDC.get("correlationId");
        String body = "{\"code\":\"RATE_LIMIT_EXCEEDED\",\"message\":\"Too many requests; try again later.\","
                + "\"correlationId\":" + json(cid) + ",\"timestamp\":\"" + Instant.now() + "\",\"details\":[]}";
        response.getWriter().write(body);
    }

    private static String json(String value) {
        if (value == null) return "null";
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
