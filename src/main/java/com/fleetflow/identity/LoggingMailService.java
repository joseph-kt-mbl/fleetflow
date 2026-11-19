package com.fleetflow.identity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * DEVELOPMENT ONLY: "sends" the email by writing the link to the application log, so you can test the
 * flow without a mail server. Do not use in production: reset links are credentials and must not be logged.
 */
@Component
public class LoggingMailService implements MailService {
    private static final Logger log = LoggerFactory.getLogger(LoggingMailService.class);

    @Override
    public void sendPasswordReset(String toEmail, String name, String resetLink) {
        log.info("[DEV MAIL] To: {} ({}) - password reset link: {}", toEmail, name, resetLink);
    }
}
