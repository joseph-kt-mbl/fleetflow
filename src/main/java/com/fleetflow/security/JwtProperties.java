package com.fleetflow.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fleetflow.security")
public record JwtProperties(String secret, String issuer, Duration accessTokenTtl) {}
