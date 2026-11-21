package com.fleetflow.identity;

import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Removes long-expired refresh tokens and sessions once a day (tokens first: they reference sessions). */
@Component
@EnableScheduling
public class SessionCleanup {
    private static final Logger log = LoggerFactory.getLogger(SessionCleanup.class);

    private final AuthSessionRepository sessions;
    private final RefreshTokenRepository tokens;

    public SessionCleanup(AuthSessionRepository sessions, RefreshTokenRepository tokens) {
        this.sessions = sessions; this.tokens = tokens;
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void purge() {
        Instant cutoff = Instant.now().minus(Duration.ofDays(1));
        int t = tokens.deleteExpired(cutoff);
        int s = sessions.deleteExpired(cutoff);
        log.info("Session cleanup removed {} refresh tokens and {} sessions", t, s);
    }
}
