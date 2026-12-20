package com.fleetflow.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import com.fleetflow.identity.OAuthAccountLinkService;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Binds a Google link intent to the browser that started it. The raw link token lives only in
 * this HttpOnly cookie, never in a URL, so a crafted link cannot make a victim present it.
 */
public final class OAuthLinkCookie {

    public static final String NAME = "ff_oauth_link";

    private OAuthLinkCookie() {}

    public static void issue(HttpServletResponse response, String token, boolean secure) {
        ResponseCookie cookie = ResponseCookie.from(NAME, token)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax") // callback is a top-level navigation from Google; Strict would drop it
                .path("/")
                .maxAge(Duration.ofSeconds(OAuthAccountLinkService.LINK_INTENT_LIFETIME_SECONDS))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public static String read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie c : cookies) {
            if (NAME.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
                return c.getValue();
            }
        }
        return null;
    }

    /** Reads the cookie and expires it in the same step. Emits Set-Cookie only if one was sent. */
    public static String consume(HttpServletRequest request, HttpServletResponse response, boolean secure) {
        String token = read(request);
        if (request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (NAME.equals(c.getName())) {
                    ResponseCookie expired = ResponseCookie.from(NAME, "")
                            .httpOnly(true)
                            .secure(secure)
                            .sameSite("Lax")
                            .path("/")
                            .maxAge(Duration.ZERO)
                            .build();
                    response.addHeader(HttpHeaders.SET_COOKIE, expired.toString());
                    break;
                }
            }
        }
        return token;
    }

    public static boolean matches(String sessionToken, String cookieToken) {
        if (sessionToken == null || sessionToken.isBlank() || cookieToken == null || cookieToken.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                sessionToken.getBytes(StandardCharsets.UTF_8),
                cookieToken.getBytes(StandardCharsets.UTF_8));
    }
}