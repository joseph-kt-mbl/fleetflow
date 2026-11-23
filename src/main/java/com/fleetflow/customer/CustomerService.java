package com.fleetflow.customer;
import org.springframework.data.domain.Page;
import com.fleetflow.common.audit.AuditService;
import com.fleetflow.common.Errors;
import com.fleetflow.common.PageResponse;
import com.fleetflow.customer.CustomerDtos.CustomerRequest;
import com.fleetflow.customer.CustomerDtos.CustomerResponse;
import com.fleetflow.customer.CustomerDtos.CustomerWithoutContactsResponse;
import com.fleetflow.customer.CustomerDtos.CustomerUpdate;
import com.fleetflow.identity.MembershipService;
import com.fleetflow.security.CurrentUser;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {
    private final CustomerRepository customers;
    private final CustomerContactRepository contactRepository;
    private final MembershipService memberships;
    private final AuditService audit;

    public CustomerService(CustomerRepository customers, CustomerContactRepository contactRepository, MembershipService memberships, AuditService audit) {
        this.customers = customers; this.contactRepository = contactRepository; this.memberships = memberships; this.audit = audit;
    }

    @Transactional
    public CustomerResponse create(CurrentUser me, CustomerRequest r) {

        checkUser(me.tenantId(), r.userId());

        Customer c = customers.save(
                new Customer(me.tenantId(), r.userId(), r.name().trim())
        );

        CustomerContact contact = new CustomerContact(
                me.tenantId(),
                c.getId(),
                r.contactName().trim(),
                r.jobTitle(),
                r.email(),
                r.phone(),
                Boolean.TRUE
        );

        contactRepository.save(contact);

        audit.record(
                me.tenantId(),
                me.userId(),
                "CUSTOMER_CREATED",
                "Customer",
                c.getId(),
                c.getName()
        );

        return CustomerResponse.from(c, List.of(contact));
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> list(
            CurrentUser me,
            CustomerStatus status,
            int page,
            int size
    ) {
        Pageable p = PageResponse.pageable(page, size, Sort.by("name"));

        Page<Customer> customersPage = status == null
                ? customers.findByTenantId(me.tenantId(), p)
                : customers.findByTenantIdAndStatus(me.tenantId(), status, p);

        List<CustomerResponse> responses = customersPage.getContent()
                .stream()
                .map(customer -> {
                    List<CustomerContact> contacts =
                            contactRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAsc(
                                    me.tenantId(),
                                    customer.getId()
                            );

                    return CustomerResponse.from(customer, contacts);
                })
                .toList();

        return new PageResponse<>(
                responses,
                customersPage.getNumber(),
                customersPage.getSize(),
                customersPage.getTotalElements(),
                customersPage.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(CurrentUser me, UUID id) {

        Customer customer = require(me.tenantId(), id);

        List<CustomerContact> contacts =
                contactRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAsc(
                        me.tenantId(),
                        customer.getId()
                );

        return CustomerResponse.from(customer, contacts);
    }
    
    @Transactional
    public CustomerWithoutContactsResponse update(CurrentUser me, UUID id, CustomerUpdate r) {
        Customer c = require(me.tenantId(), id);
        if (r.userId() != null) { checkUser(me.tenantId(), r.userId()); c.setUserId(r.userId()); }
        if (r.name() != null) c.setName(r.name().trim());
        audit.record(me.tenantId(), me.userId(), "CUSTOMER_UPDATED", "Customer", c.getId(), c.getName());
        return CustomerWithoutContactsResponse.from(c);
    }

    @Transactional
    public CustomerWithoutContactsResponse archive(CurrentUser me, UUID id) {
        Customer c = require(me.tenantId(), id);
        c.setStatus(CustomerStatus.ARCHIVED);
        audit.record(me.tenantId(), me.userId(), "CUSTOMER_ARCHIVED", "Customer", c.getId(), c.getName());
        return CustomerWithoutContactsResponse.from(c);
    }

    private void checkUser(UUID tenantId, UUID userId) {
        if (userId != null && !memberships.isActiveMember(tenantId, userId)) {
            throw new Errors.BusinessRule("The linked user is not an active member of this company");
        }
    }

    // ---------------- internal API ----------------
    @Transactional(readOnly = true)
    public Customer require(UUID tenantId, UUID id) {
        return customers.findByIdAndTenantId(id, tenantId).orElseThrow(() -> new Errors.NotFound("Customer not found"));
    }

    @Transactional(readOnly = true)
    public Customer requireActive(UUID tenantId, UUID id) {
        Customer c = require(tenantId, id);
        if (c.getStatus() != CustomerStatus.ACTIVE) throw new Errors.BusinessRule("Customer is archived");
        return c;
    }

    @Transactional(readOnly = true)
    public List<UUID> idsForUser(UUID tenantId, UUID userId) {
        return customers.findByTenantIdAndUserId(tenantId, userId).stream().map(Customer::getId).toList();
    }

    @Transactional(readOnly = true)
    public boolean userOwns(UUID tenantId, UUID customerId, UUID userId) {
        return customers.findByIdAndTenantId(customerId, tenantId).map(c -> userId.equals(c.getUserId())).orElse(false);
    }

    @Transactional(readOnly = true)
    public Optional<UUID> userIdOf(UUID tenantId, UUID customerId) {
        return customers.findByIdAndTenantId(customerId, tenantId).map(Customer::getUserId);
    }
}