package com.fleetflow.customer;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.common.Errors;
import com.fleetflow.customer.CustomerDetailsDtos.ContactRequest;
import com.fleetflow.customer.CustomerDetailsDtos.ContactResponse;
import com.fleetflow.customer.CustomerDetailsDtos.ContactUpdate;
import com.fleetflow.security.CurrentUser;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerContactService {
    private final CustomerContactRepository contacts;
    private final CustomerService customers;
    private final AuditService audit;

    public CustomerContactService(CustomerContactRepository contacts, CustomerService customers, AuditService audit) {
        this.contacts = contacts; this.customers = customers; this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<ContactResponse> list(CurrentUser me, UUID customerId) {
        customers.require(me.tenantId(), customerId);
        return contacts.findByTenantIdAndCustomerIdOrderByCreatedAtAsc(me.tenantId(), customerId).stream()
                .map(ContactResponse::from).toList();
    }

    /** The first contact of a customer is always primary; marking a new one primary demotes the old one. */
    @Transactional
    public ContactResponse create(CurrentUser me, UUID customerId, ContactRequest r) {
        customers.require(me.tenantId(), customerId);
        List<CustomerContact> existing = contacts.findByTenantIdAndCustomerIdOrderByCreatedAtAsc(me.tenantId(), customerId);
        boolean primary = existing.isEmpty() || Boolean.TRUE.equals(r.primary());
        if (primary) existing.forEach(c -> c.setPrimaryContact(false));
        CustomerContact c = contacts.save(new CustomerContact(me.tenantId(), customerId, r.name().trim(),
                r.jobTitle(), r.email(), r.phone(), primary));
        audit.record(me.tenantId(), me.userId(), "CUSTOMER_CONTACT_CREATED", "CustomerContact", c.getId(), c.getName());
        return ContactResponse.from(c);
    }

    @Transactional
    public ContactResponse update(CurrentUser me, UUID customerId, UUID contactId, ContactUpdate r) {
        CustomerContact c = require(me.tenantId(), customerId, contactId);
        if (r.name() != null) {
            String name = r.name().trim();
            if (name.isEmpty()) throw new Errors.BusinessRule("name cannot be blank");
            c.setName(name);
        }
        if (r.jobTitle() != null) c.setJobTitle(r.jobTitle());
        if (r.email() != null) c.setEmail(r.email());
        if (r.phone() != null) c.setPhone(r.phone());
        if (r.primary() != null) {
            if (r.primary() && !c.isPrimaryContact()) {
                contacts.findByTenantIdAndCustomerIdOrderByCreatedAtAsc(me.tenantId(), customerId)
                        .forEach(o -> o.setPrimaryContact(false));
                c.setPrimaryContact(true);
            } else if (!r.primary() && c.isPrimaryContact()) {
                throw new Errors.BusinessRule("The primary contact cannot be unset; mark another contact as primary instead");
            }
        }
        audit.record(me.tenantId(), me.userId(), "CUSTOMER_CONTACT_UPDATED", "CustomerContact", c.getId(), c.getName());
        return ContactResponse.from(c);
    }

    /** Deleting the primary contact promotes the oldest remaining one. */
    @Transactional
    public void delete(CurrentUser me, UUID customerId, UUID contactId) {
        CustomerContact c = require(me.tenantId(), customerId, contactId);
        boolean wasPrimary = c.isPrimaryContact();
        contacts.delete(c);
        if (wasPrimary) {
            contacts.findByTenantIdAndCustomerIdOrderByCreatedAtAsc(me.tenantId(), customerId).stream()
                    .filter(o -> !o.getId().equals(contactId)).findFirst().ifPresent(o -> o.setPrimaryContact(true));
        }
        audit.record(me.tenantId(), me.userId(), "CUSTOMER_CONTACT_DELETED", "CustomerContact", contactId, c.getName());
    }

    private CustomerContact require(UUID tenantId, UUID customerId, UUID contactId) {
        customers.require(tenantId, customerId);
        return contacts.findByIdAndTenantIdAndCustomerId(contactId, tenantId, customerId)
                .orElseThrow(() -> new Errors.NotFound("Contact not found"));
    }
}
