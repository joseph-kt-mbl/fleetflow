package com.fleetflow.dispatch;

import java.util.UUID;

public record AssignmentCreated(UUID tenantId, UUID assignmentId, UUID shipmentId, String reference,
                                UUID driverUserId, UUID customerId, UUID assignedBy) {}
