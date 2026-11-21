package com.fleetflow.identity;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * refreshTtl:   lifetime of one refresh token (slides forward on every rotation).
 * absoluteTtl:  hard limit for a whole session, however often it is refreshed.
 * reuseGrace:   a refresh token used again within this window is just rejected (multi-tab race);
 *               after it, reuse is treated as theft and the whole session is revoked.
 */
@ConfigurationProperties(prefix = "fleetflow.session")
public record SessionProperties(Duration refreshTtl, Duration absoluteTtl, Duration reuseGrace) {}
