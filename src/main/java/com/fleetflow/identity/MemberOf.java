package com.fleetflow.identity;

import com.fleetflow.security.Role;
import java.util.UUID;

/** A workspace the user may sign in to. */
public record MemberOf(UUID tenantId, String tenantName, Role role) {}
