package com.fleetflow.common;

/** Thrown when rate-limit storage is unavailable. Requests must fail closed. */
public class RateLimitUnavailableException extends RuntimeException {
    public RateLimitUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
