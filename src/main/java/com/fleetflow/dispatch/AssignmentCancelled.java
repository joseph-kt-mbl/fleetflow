package com.fleetflow.dispatch;

import java.util.UUID;

public record AssignmentCancelled(UUID tenantId, UUID assignmentId, UUID shipmentId, String reference,
                                  UUID driverUserId, String reason) {}
