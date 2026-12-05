package com.fleetflow.identity;

import java.util.UUID;

import com.fleetflow.security.Role;

/** A workspace the user may sign in to. */
public record MemberOf(UUID tenantId, String tenantName, Role role) {}
