package com.fleetflow.identity;

/** Outgoing email port. Replace the default logging implementation with a real provider (SMTP, SES, SendGrid...). */
public interface MailService {
    void sendPasswordReset(String toEmail, String name, String resetLink);
}
