package com.fleetflow.identity;

import com.fleetflow.security.Role;
import java.util.UUID;

public record MemberView(UUID id, UUID userId, String email, String name, Role role, MembershipStatus status) {}
