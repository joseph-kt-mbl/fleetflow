package com.fleetflow.customer;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.common.Errors;
import com.fleetflow.customer.CustomerDetailsDtos.AddressRequest;
import com.fleetflow.customer.CustomerDetailsDtos.AddressResponse;
import com.fleetflow.customer.CustomerDetailsDtos.AddressUpdate;
import com.fleetflow.security.CurrentUser;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerAddressService {
    private final CustomerAddressRepository addresses;
    private final CustomerService customers;
    private final AuditService audit;

    public CustomerAddressService(CustomerAddressRepository addresses, CustomerService customers, AuditService audit) {
        this.addresses = addresses; this.customers = customers; this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> list(CurrentUser me, UUID customerId, boolean includeArchived) {
        customers.require(me.tenantId(), customerId);
        List<CustomerAddress> found = includeArchived
                ? addresses.findByTenantIdAndCustomerIdOrderByCreatedAtAsc(me.tenantId(), customerId)
                : addresses.findByTenantIdAndCustomerIdAndActiveTrueOrderByCreatedAtAsc(me.tenantId(), customerId);
        return found.stream().map(AddressResponse::from).toList();
    }

    @Transactional
    public AddressResponse create(CurrentUser me, UUID customerId, AddressRequest r) {
        customers.require(me.tenantId(), customerId);
        CustomerAddress a = addresses.save(new CustomerAddress(me.tenantId(), customerId, r.label().trim(), r.purpose(),
                r.address().trim(), r.city().trim(), r.country().trim()));
        audit.record(me.tenantId(), me.userId(), "CUSTOMER_ADDRESS_CREATED", "CustomerAddress", a.getId(), a.getLabel());
        return AddressResponse.from(a);
    }

    /** Editing a saved address never changes shipments already created from it (they hold a snapshot). */
    @Transactional
    public AddressResponse update(CurrentUser me, UUID customerId, UUID addressId, AddressUpdate r) {
        CustomerAddress a = require(me.tenantId(), customerId, addressId);
        if (r.label() != null) a.setLabel(nonBlank(r.label(), "label"));
        if (r.purpose() != null) a.setPurpose(r.purpose());
        if (r.address() != null) a.setAddress(nonBlank(r.address(), "address"));
        if (r.city() != null) a.setCity(nonBlank(r.city(), "city"));
        if (r.country() != null) a.setCountry(nonBlank(r.country(), "country"));
        audit.record(me.tenantId(), me.userId(), "CUSTOMER_ADDRESS_UPDATED", "CustomerAddress", a.getId(), a.getLabel());
        return AddressResponse.from(a);
    }

    @Transactional
    public void archive(CurrentUser me, UUID customerId, UUID addressId) {
        CustomerAddress a = require(me.tenantId(), customerId, addressId);
        a.setActive(false);
        audit.record(me.tenantId(), me.userId(), "CUSTOMER_ADDRESS_ARCHIVED", "CustomerAddress", a.getId(), a.getLabel());
    }

    /**
     * Used by shipments: returns a saved address that may be copied into a shipment. It must belong to the same
     * customer and company, be active, and allow the requested use (pickup or delivery).
     */
    @Transactional(readOnly = true)
    public CustomerAddress requireUsable(UUID tenantId, UUID customerId, UUID addressId, boolean forPickup) {
        CustomerAddress a = addresses.findByIdAndTenantIdAndCustomerId(addressId, tenantId, customerId)
                .orElseThrow(() -> new Errors.NotFound("Saved address not found for this customer"));
        if (!a.isActive()) throw new Errors.BusinessRule("The saved address '" + a.getLabel() + "' is archived");
        boolean allowed = a.getPurpose() == AddressPurpose.BOTH
                || a.getPurpose() == (forPickup ? AddressPurpose.PICKUP : AddressPurpose.DELIVERY);
        if (!allowed) {
            throw new Errors.BusinessRule("The saved address '" + a.getLabel() + "' cannot be used for "
                    + (forPickup ? "pickup" : "delivery"));
        }
        return a;
    }

    private CustomerAddress require(UUID tenantId, UUID customerId, UUID addressId) {
        customers.require(tenantId, customerId);
        return addresses.findByIdAndTenantIdAndCustomerId(addressId, tenantId, customerId)
                .orElseThrow(() -> new Errors.NotFound("Address not found"));
    }

    private static String nonBlank(String value, String field) {
        String v = value.trim();
        if (v.isEmpty()) throw new Errors.BusinessRule(field + " cannot be blank");
        return v;
    }
}
