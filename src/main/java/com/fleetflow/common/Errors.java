package com.fleetflow.common;

/** Domain exceptions mapped to HTTP responses by {@link GlobalExceptionHandler}. */
public final class Errors {
    private Errors() {}

    public static class NotFound extends RuntimeException {
        public NotFound(String message) { super(message); }
    }
    public static class Conflict extends RuntimeException {
        public Conflict(String message) { super(message); }
    }

    /** A verified email already belongs to a different FleetFlow identity. */
    public static class OAuthEmailConflict extends Conflict {
        public OAuthEmailConflict(String message) { super(message); }
    }
    public static class BusinessRule extends RuntimeException {
        public BusinessRule(String message) { super(message); }
    }
    public static class Unauthorized extends RuntimeException {
        public Unauthorized(String message) { super(message); }
    }
    public static class EmailNotVerified extends RuntimeException {
        public EmailNotVerified() { super("Verify your email address to activate your workspace"); }
    }
    public static class TenantContextRequired extends RuntimeException {
        public TenantContextRequired() { super("An active company workspace must be selected first"); }
    }
}
