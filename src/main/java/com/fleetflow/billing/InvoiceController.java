package com.fleetflow.billing;

import com.fleetflow.billing.BillingDtos.CreateInvoiceRequest;
import com.fleetflow.billing.BillingDtos.InvoiceResponse;
import com.fleetflow.billing.BillingDtos.PaymentUpdateRequest;
import com.fleetflow.common.PageResponse;
import com.fleetflow.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/invoices")
public class InvoiceController {
    private final InvoiceService service;

    public InvoiceController(InvoiceService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('invoice:issue')")
    public InvoiceResponse create(@Valid @RequestBody CreateInvoiceRequest r) { return service.create(CurrentUser.require(), r); }

    @GetMapping
    @PreAuthorize("hasAuthority('invoice:read')")
    public PageResponse<InvoiceResponse> list(@RequestParam(required = false) PaymentStatus paymentStatus,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return service.list(CurrentUser.require(), paymentStatus, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('invoice:read')")
    public InvoiceResponse get(@PathVariable UUID id) { return service.get(CurrentUser.require(), id); }

    @PatchMapping("/{id}/payment-status")
    @PreAuthorize("hasAuthority('invoice:update_payment')")
    public InvoiceResponse updatePayment(@PathVariable UUID id, @Valid @RequestBody PaymentUpdateRequest r) {
        return service.updatePayment(CurrentUser.require(), id, r);
    }
}
