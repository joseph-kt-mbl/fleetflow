package com.fleetflow.common;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fleetflow.rate-limit")
public record RateLimitProperties(
        boolean enabled,
        Duration window,
        int loginMax,
        int refreshMax,
        int forgotPasswordMax,
        int resetPasswordMax,
        int registerMax,
        int verificationMax,
        int invitationMax,
        int oauthMax) {

    public RateLimitProperties {
        if (window == null) window = Duration.ofMinutes(1);
        if (loginMax <= 0) loginMax = 10;
        if (refreshMax <= 0) refreshMax = 30;
        if (forgotPasswordMax <= 0) forgotPasswordMax = 5;
        if (resetPasswordMax <= 0) resetPasswordMax = 10;
        if (registerMax <= 0) registerMax = 10;
        if (verificationMax <= 0) verificationMax = 10;
        if (invitationMax <= 0) invitationMax = 20;
        if (oauthMax <= 0) oauthMax = 20;
    }
}
