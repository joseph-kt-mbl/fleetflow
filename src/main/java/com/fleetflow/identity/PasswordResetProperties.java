package com.fleetflow.identity;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** linkTemplate must contain one %s, which receives the one-time token. */
@ConfigurationProperties(prefix = "fleetflow.password-reset")
public record PasswordResetProperties(Duration ttl, String linkTemplate) {}
