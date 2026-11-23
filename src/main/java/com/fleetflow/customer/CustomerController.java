package com.fleetflow.customer;

import com.fleetflow.common.PageResponse;
import com.fleetflow.customer.CustomerDtos.CustomerRequest;
import com.fleetflow.customer.CustomerDtos.CustomerResponse;
import com.fleetflow.customer.CustomerDtos.CustomerWithoutContactsResponse;
import com.fleetflow.customer.CustomerDtos.CustomerUpdate;
import com.fleetflow.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {
    private final CustomerService service;

    public CustomerController(CustomerService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('customer:create')")
    public CustomerResponse create(@Valid @RequestBody CustomerRequest r) { return service.create(CurrentUser.require(), r); }

    @GetMapping
    @PreAuthorize("hasAuthority('customer:read')")
    public PageResponse<CustomerResponse> list(@RequestParam(required = false) CustomerStatus status,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return service.list(CurrentUser.require(), status, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('customer:read')")
    public CustomerResponse get(@PathVariable UUID id) { return service.get(CurrentUser.require(), id); }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAuthority('customer:update')")
    public CustomerWithoutContactsResponse update(@PathVariable UUID id, @Valid @RequestBody CustomerUpdate r) {
        return service.update(CurrentUser.require(), id, r);
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("hasAuthority('customer:update')")
    public CustomerWithoutContactsResponse archive(@PathVariable UUID id) { return service.archive(CurrentUser.require(), id); }
}
