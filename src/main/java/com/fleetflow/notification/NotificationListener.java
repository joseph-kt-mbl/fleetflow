package com.fleetflow.notification;

import com.fleetflow.customer.CustomerService;
import com.fleetflow.dispatch.AssignmentCancelled;
import com.fleetflow.dispatch.AssignmentCreated;
import com.fleetflow.shipment.ShipmentStatus;
import com.fleetflow.shipment.ShipmentStatusChanged;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Reacts to domain events and creates in-app notifications (FR-NTF-01/02). */
@Component
public class NotificationListener {
    private static final Set<ShipmentStatus> NOTIFY = Set.of(ShipmentStatus.ASSIGNED, ShipmentStatus.PICKED_UP,
            ShipmentStatus.IN_TRANSIT, ShipmentStatus.DELIVERED, ShipmentStatus.DELIVERY_FAILED,
            ShipmentStatus.CANCELLED, ShipmentStatus.ON_HOLD);

    private final NotificationService notifications;
    private final CustomerService customers;

    public NotificationListener(NotificationService notifications, CustomerService customers) {
        this.notifications = notifications; this.customers = customers;
    }

    @EventListener
    public void on(AssignmentCreated e) {
        notifications.notify(e.tenantId(), e.driverUserId(), "ASSIGNMENT_CREATED", "New assignment",
                "You have been assigned shipment " + e.reference(), "Assignment", e.assignmentId());
    }

    @EventListener
    public void on(AssignmentCancelled e) {
        notifications.notify(e.tenantId(), e.driverUserId(), "ASSIGNMENT_CANCELLED", "Assignment cancelled",
                "Your assignment for shipment " + e.reference() + " was cancelled: " + e.reason(), "Assignment", e.assignmentId());
    }

    @EventListener
    public void on(ShipmentStatusChanged e) {
        if (!NOTIFY.contains(e.to())) return;
        Set<UUID> recipients = new LinkedHashSet<>();
        if (e.createdBy() != null && !e.createdBy().equals(e.actorUserId())) recipients.add(e.createdBy());
        customers.userIdOf(e.tenantId(), e.customerId()).ifPresent(recipients::add);
        String message = "Shipment " + e.reference() + " is now " + e.to();
        for (UUID user : recipients) {
            notifications.notify(e.tenantId(), user, "SHIPMENT_STATUS", "Shipment update", message, "Shipment", e.shipmentId());
        }
    }
}
