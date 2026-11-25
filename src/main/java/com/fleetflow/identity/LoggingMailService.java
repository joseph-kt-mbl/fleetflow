package com.fleetflow.identity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * DEVELOPMENT ONLY: "sends" the email by writing the link to the application log, so you can test the flows without
 * a mail server. Do not use in production: these links are credentials and must not be logged.
 */
@Component
public class LoggingMailService implements MailService {
    private static final Logger log = LoggerFactory.getLogger(LoggingMailService.class);

    @Override
    public void sendPasswordReset(String toEmail, String name, String resetLink) {
        log.info("[DEV MAIL] To: {} ({}) - password reset link: {}", toEmail, name, resetLink);
    }

    @Override
    public void sendEmailVerification(String toEmail, String name, String verificationLink) {
        log.info("[DEV MAIL] To: {} ({}) - email verification link: {}", toEmail, name, verificationLink);
    }

    @Override
    public void sendInvitation(String toEmail, String inviterName, String companyName, String invitationLink) {
        log.info("[DEV MAIL] To: {} - {} invited you to {} - invitation link: {}", toEmail, inviterName, companyName, invitationLink);
    }
}
