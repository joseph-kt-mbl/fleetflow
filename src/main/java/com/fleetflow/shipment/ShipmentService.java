package com.fleetflow.shipment;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.common.Errors;
import com.fleetflow.common.PageResponse;
import com.fleetflow.common.SequenceService;
import com.fleetflow.customer.Customer;
import com.fleetflow.customer.CustomerAddress;
import com.fleetflow.customer.CustomerAddressService;
import com.fleetflow.customer.CustomerService;
import com.fleetflow.security.CurrentUser;
import com.fleetflow.security.Role;
import com.fleetflow.shipment.ShipmentDtos.PlaceDto;
import com.fleetflow.shipment.ShipmentDtos.ShipmentRequest;
import com.fleetflow.shipment.ShipmentDtos.ShipmentResponse;
import com.fleetflow.shipment.ShipmentDtos.ShipmentUpdate;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShipmentService {
    private final ShipmentRepository shipments;
    private final ShipmentStatusHistoryRepository history;
    private final CustomerService customers;
    private final CustomerAddressService addresses;
    private final SequenceService sequences;
    private final ApplicationEventPublisher events;
    private final AuditService audit;

    public ShipmentService(ShipmentRepository shipments, ShipmentStatusHistoryRepository history, CustomerService customers,
                           CustomerAddressService addresses, SequenceService sequences, ApplicationEventPublisher events,
                           AuditService audit) {
        this.shipments = shipments; this.history = history; this.customers = customers; this.addresses = addresses;
        this.sequences = sequences; this.events = events; this.audit = audit;
    }

    // ---------------- UC-06 create ----------------
    @Transactional
    public ShipmentResponse create(CurrentUser me, ShipmentRequest r) {
        Customer c = customers.requireActive(me.tenantId(), r.customerId());
        checkDates(r.requestedPickupAt(), r.requestedDeliveryBy());
        String ref = "SHP-%06d".formatted(sequences.next(me.tenantId(), SequenceService.SHIPMENT));
        if (r.pickup() == null && r.pickupAddressId() == null) {
            throw new Errors.BusinessRule("Send pickup or pickupAddressId");
        }
        if (r.destination() == null && r.destinationAddressId() == null) {
            throw new Errors.BusinessRule("Send destination or destinationAddressId");
        }
        Shipment s = new Shipment(me.tenantId(), ref, c.getId(), me.userId());
        applyPickup(s, me.tenantId(), r.pickup(), r.pickupAddressId());
        applyDestination(s, me.tenantId(), r.destination(), r.destinationAddressId());
        s.setCargoDescription(r.cargoDescription());
        s.setWeightKg(r.weightKg());
        s.setVolume(r.volume());
        s.setRequestedPickupAt(r.requestedPickupAt());
        s.setRequestedDeliveryBy(r.requestedDeliveryBy());
        s = shipments.save(s);
        history.save(new ShipmentStatusHistory(me.tenantId(), s.getId(), null, ShipmentStatus.DRAFT, me.userId(), "Created"));
        audit.record(me.tenantId(), me.userId(), "SHIPMENT_CREATED", "Shipment", s.getId(), ref);
        if (r.submit() == null || r.submit()) {
            applyTransition(s, ShipmentStatus.PENDING_DISPATCH, me.userId(), "Submitted for dispatch");
        }
        return ShipmentResponse.from(s);
    }

    @Transactional
    public ShipmentResponse update(CurrentUser me, UUID id, ShipmentUpdate r) {
        Shipment s = requireForUpdate(me.tenantId(), id);
        if (!s.getStatus().isEditable()) {
            throw new Errors.BusinessRule("Shipment in status " + s.getStatus() + " can no longer be edited");
        }
        if (r.pickup() != null || r.pickupAddressId() != null) applyPickup(s, me.tenantId(), r.pickup(), r.pickupAddressId());
        if (r.destination() != null || r.destinationAddressId() != null) {
            applyDestination(s, me.tenantId(), r.destination(), r.destinationAddressId());
        }
        if (r.cargoDescription() != null) s.setCargoDescription(r.cargoDescription());
        if (r.weightKg() != null) s.setWeightKg(r.weightKg());
        if (r.volume() != null) s.setVolume(r.volume());
        if (r.requestedPickupAt() != null) s.setRequestedPickupAt(r.requestedPickupAt());
        if (r.requestedDeliveryBy() != null) s.setRequestedDeliveryBy(r.requestedDeliveryBy());
        checkDates(s.getRequestedPickupAt(), s.getRequestedDeliveryBy());
        audit.record(me.tenantId(), me.userId(), "SHIPMENT_UPDATED", "Shipment", s.getId(), s.getReference());
        return ShipmentResponse.from(s);
    }

    /** Pickup from a saved address (copied as a snapshot, link remembered) or from an explicit place (link cleared). */
    private void applyPickup(Shipment s, UUID tenantId, PlaceDto place, UUID addressId) {
        if (place != null && addressId != null) {
            throw new Errors.BusinessRule("Send either pickup or pickupAddressId, not both");
        }
        if (addressId != null) {
            CustomerAddress a = addresses.requireUsable(tenantId, s.getCustomerId(), addressId, true);
            s.setPickup(a.getAddress(), a.getCity(), a.getCountry());
            s.setPickupAddressId(a.getId());
        } else {
            s.setPickup(place.address(), place.city(), place.country());
            s.setPickupAddressId(null);
        }
    }

    private void applyDestination(Shipment s, UUID tenantId, PlaceDto place, UUID addressId) {
        if (place != null && addressId != null) {
            throw new Errors.BusinessRule("Send either destination or destinationAddressId, not both");
        }
        if (addressId != null) {
            CustomerAddress a = addresses.requireUsable(tenantId, s.getCustomerId(), addressId, false);
            s.setDestination(a.getAddress(), a.getCity(), a.getCountry());
            s.setDestinationAddressId(a.getId());
        } else {
            s.setDestination(place.address(), place.city(), place.country());
            s.setDestinationAddressId(null);
        }
    }

    // ---------------- reads (customers only see their own shipments) ----------------
    @Transactional(readOnly = true)
    public ShipmentResponse get(CurrentUser me, UUID id) { return ShipmentResponse.from(getVisible(me, id)); }

    @Transactional(readOnly = true)
    public PageResponse<ShipmentResponse> list(CurrentUser me, ShipmentStatus status, int page, int size) {
        Pageable p = PageResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Shipment> result;
        if (me.role() == Role.CUSTOMER_USER) {
            List<UUID> ids = customers.idsForUser(me.tenantId(), me.userId());
            if (ids.isEmpty()) {
                result = Page.empty(p);
            } else {
                result = status == null ? shipments.findByTenantIdAndCustomerIdIn(me.tenantId(), ids, p)
                        : shipments.findByTenantIdAndCustomerIdInAndStatus(me.tenantId(), ids, status, p);
            }
        } else {
            result = status == null ? shipments.findByTenantId(me.tenantId(), p)
                    : shipments.findByTenantIdAndStatus(me.tenantId(), status, p);
        }
        return PageResponse.of(result, ShipmentResponse::from);
    }

    /** Resolves a shipment the current user is allowed to see; otherwise behaves as not found. */
    @Transactional(readOnly = true)
    public Shipment getVisible(CurrentUser me, UUID id) {
        Shipment s = require(me.tenantId(), id);
        if (me.role() == Role.CUSTOMER_USER && !customers.userOwns(me.tenantId(), s.getCustomerId(), me.userId())) {
            throw new Errors.NotFound("Shipment not found");
        }
        return s;
    }

    // ---------------- lifecycle commands ----------------
    /** Only a draft (or a failed delivery that is being retried) can be submitted; an ASSIGNED shipment must keep its assignment. */
    @Transactional
    public ShipmentResponse submit(CurrentUser me, UUID id) {
        return transitionFrom(me, id, EnumSet.of(ShipmentStatus.DRAFT, ShipmentStatus.DELIVERY_FAILED),
                ShipmentStatus.PENDING_DISPATCH, "Submitted for dispatch");
    }

    @Transactional
    public ShipmentResponse hold(CurrentUser me, UUID id, String reason) { return transition(me, id, ShipmentStatus.ON_HOLD, reason); }

    @Transactional
    public ShipmentResponse release(CurrentUser me, UUID id) {
        return transitionFrom(me, id, EnumSet.of(ShipmentStatus.ON_HOLD), ShipmentStatus.PENDING_DISPATCH, "Released from hold");
    }

    /** Cancelling an assigned shipment also cancels its active assignment (dispatch listens to the event). */
    @Transactional
    public ShipmentResponse cancel(CurrentUser me, UUID id, String reason) {
        ShipmentResponse r = transition(me, id, ShipmentStatus.CANCELLED, reason);
        audit.record(me.tenantId(), me.userId(), "SHIPMENT_CANCELLED", "Shipment", id, reason);
        return r;
    }

    /** Like {@link #transition} but also restricts the state the shipment must currently be in. */
    private ShipmentResponse transitionFrom(CurrentUser me, UUID id, Set<ShipmentStatus> allowedFrom,
                                            ShipmentStatus to, String note) {
        Shipment s = requireForUpdate(me.tenantId(), id);
        if (!allowedFrom.contains(s.getStatus())) {
            throw new Errors.BusinessRule("A shipment in status " + s.getStatus() + " cannot be moved to " + to + " this way");
        }
        applyTransition(s, to, me.userId(), note);
        return ShipmentResponse.from(s);
    }

    private ShipmentResponse transition(CurrentUser me, UUID id, ShipmentStatus to, String note) {
        Shipment s = requireForUpdate(me.tenantId(), id);
        applyTransition(s, to, me.userId(), note);
        return ShipmentResponse.from(s);
    }

    /** The single place where a shipment status changes. The caller must already hold the row lock. */
    @Transactional
    public void applyTransition(Shipment s, ShipmentStatus to, UUID actor, String note) {
        ShipmentStatus from = s.getStatus();
        if (!from.canTransitionTo(to)) {
            throw new Errors.BusinessRule("Invalid shipment transition: " + from + " -> " + to);
        }
        s.setStatus(to);
        if (to == ShipmentStatus.DELIVERED) s.setDeliveredAt(Instant.now());
        history.save(new ShipmentStatusHistory(s.getTenantId(), s.getId(), from, to, actor, note));
        events.publishEvent(new ShipmentStatusChanged(s.getTenantId(), s.getId(), s.getReference(), from, to, actor,
                s.getCustomerId(), s.getCreatedBy()));
    }

    // ---------------- internal API ----------------
    @Transactional(readOnly = true)
    public Shipment require(UUID tenantId, UUID id) {
        return shipments.findByIdAndTenantId(id, tenantId).orElseThrow(() -> new Errors.NotFound("Shipment not found"));
    }

    @Transactional
    public Shipment requireForUpdate(UUID tenantId, UUID id) {
        return shipments.findForUpdate(id, tenantId).orElseThrow(() -> new Errors.NotFound("Shipment not found"));
    }

    private static void checkDates(Instant pickup, Instant deliverBy) {
        if (pickup != null && deliverBy != null && !deliverBy.isAfter(pickup)) {
            throw new Errors.BusinessRule("requestedDeliveryBy must be after requestedPickupAt");
        }
    }
}
