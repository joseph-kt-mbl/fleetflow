package com.fleetflow.identity;

import com.fleetflow.security.Role;
import java.util.UUID;

/**
 * Published in-transaction when a membership becomes usable: an invitation is accepted, or an existing
 * membership changes role/status. Other modules listen to provision their own records (for example fleet
 * creates the driver record for a DRIVER member) without identity depending on them.
 */
public record MembershipActivated(UUID tenantId, UUID userId, String email, String name, Role role) {}
