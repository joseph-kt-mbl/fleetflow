package com.fleetflow.common;

import jakarta.servlet.http.HttpServletRequest;

/** Resolves the client IP used for rate limiting. Implementations decide which request data is trusted. */
public interface ClientIpResolver {
    String resolve(HttpServletRequest request) throws ClientIpResolutionException;
}
