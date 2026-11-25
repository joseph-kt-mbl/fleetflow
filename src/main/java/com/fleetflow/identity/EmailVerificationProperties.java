package com.fleetflow.identity;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * required:     when true, a new company workspace stays UNVERIFIED (nobody can sign in) until the owner opens the
 *               emailed link. Default false for local development; set EMAIL_VERIFICATION_REQUIRED=true in production.
 * linkTemplate: contains one %s that receives the one-time token; point it at your front-end page.
 */
@ConfigurationProperties(prefix = "fleetflow.email-verification")
public record EmailVerificationProperties(
        @DefaultValue("false") boolean required,
        @DefaultValue("24h") Duration ttl,
        @DefaultValue("http://localhost:3000/verify-email?token=%s") String linkTemplate) {}
