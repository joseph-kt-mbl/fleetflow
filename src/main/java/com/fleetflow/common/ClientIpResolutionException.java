package com.fleetflow.common;

/** Signals that the client IP could not be determined safely. */
public class ClientIpResolutionException extends RuntimeException {
    public ClientIpResolutionException(String message) {
        super(message);
    }
}
