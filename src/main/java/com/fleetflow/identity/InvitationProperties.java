package com.fleetflow.identity;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * exposeToken: when true (development default) the API response to the inviter contains the invitation token, which
 *              is convenient for tests but means the inviter could accept on the invitee's behalf. When false, only the
 *              emailed link carries the token, so accepting it proves the invitee owns the mailbox (the account is then
 *              marked email-verified). Set INVITATION_EXPOSE_TOKEN=false in production.
 */
@ConfigurationProperties(prefix = "fleetflow.invitations")
public record InvitationProperties(
        @DefaultValue("true") boolean exposeToken,
        @DefaultValue("http://localhost:3000/accept-invitation?token=%s") String linkTemplate) {}
