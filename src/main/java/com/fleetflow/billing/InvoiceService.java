package com.fleetflow.billing;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.billing.BillingDtos.CreateInvoiceRequest;
import com.fleetflow.billing.BillingDtos.InvoiceResponse;
import com.fleetflow.billing.BillingDtos.PaymentUpdateRequest;
import com.fleetflow.common.Errors;
import com.fleetflow.common.PageResponse;
import com.fleetflow.common.SequenceService;
import com.fleetflow.security.CurrentUser;
import com.fleetflow.shipment.Shipment;
import com.fleetflow.shipment.ShipmentService;
import com.fleetflow.shipment.ShipmentStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoiceService {
    private final InvoiceRepository invoices;
    private final ShipmentService shipments;
    private final SequenceService sequences;
    private final AuditService audit;

    public InvoiceService(InvoiceRepository invoices, ShipmentService shipments, SequenceService sequences, AuditService audit) {
        this.invoices = invoices; this.shipments = shipments; this.sequences = sequences; this.audit = audit;
    }

    /** UC-10: only delivered shipments can be invoiced, and only once. */
    @Transactional
    public InvoiceResponse create(CurrentUser me, CreateInvoiceRequest r) {
        Shipment s = shipments.require(me.tenantId(), r.shipmentId());
        if (s.getStatus() != ShipmentStatus.DELIVERED) throw new Errors.BusinessRule("Only delivered shipments can be invoiced");
        if (invoices.existsByTenantIdAndShipmentId(me.tenantId(), s.getId())) throw new Errors.Conflict("Shipment is already invoiced");
        LocalDate issue = LocalDate.now();
        LocalDate due = r.dueDate() != null ? r.dueDate() : issue.plusDays(30);
        if (due.isBefore(issue)) throw new Errors.BusinessRule("dueDate cannot be before the issue date");
        String number = "INV-%06d".formatted(sequences.next(me.tenantId(), SequenceService.INVOICE));
        Invoice inv = invoices.save(new Invoice(me.tenantId(), number, s.getCustomerId(), s.getId(),
                r.currency().toUpperCase(Locale.ROOT), r.amount().setScale(2, RoundingMode.HALF_UP), issue, due, me.userId()));
        audit.record(me.tenantId(), me.userId(), "INVOICE_ISSUED", "Invoice", inv.getId(), number + " " + inv.getAmount() + " " + inv.getCurrency());
        return InvoiceResponse.from(inv);
    }

    @Transactional(readOnly = true)
    public PageResponse<InvoiceResponse> list(CurrentUser me, PaymentStatus status, int page, int size) {
        Pageable p = PageResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.of(status == null ? invoices.findByTenantId(me.tenantId(), p)
                : invoices.findByTenantIdAndPaymentStatus(me.tenantId(), status, p), InvoiceResponse::from);
    }

    @Transactional(readOnly = true)
    public InvoiceResponse get(CurrentUser me, UUID id) { return InvoiceResponse.from(require(me.tenantId(), id)); }

    /** FR-BIL-03/04: only the payment state can change after issue, always with an audit record. */
    @Transactional
    public InvoiceResponse updatePayment(CurrentUser me, UUID id, PaymentUpdateRequest r) {
        Invoice inv = require(me.tenantId(), id);
        BigDecimal paid = switch (r.paymentStatus()) {
            case UNPAID -> BigDecimal.ZERO;
            case PAID -> inv.getAmount();
            case PARTIALLY_PAID -> {
                BigDecimal p = r.paidAmount();
                if (p == null || p.signum() <= 0 || p.compareTo(inv.getAmount()) >= 0) {
                    throw new Errors.BusinessRule("paidAmount must be greater than 0 and less than the invoice amount");
                }
                yield p.setScale(2, RoundingMode.HALF_UP);
            }
        };
        inv.applyPayment(r.paymentStatus(), paid);
        audit.record(me.tenantId(), me.userId(), "INVOICE_PAYMENT_UPDATED", "Invoice", inv.getId(),
                r.paymentStatus() + " paid=" + paid);
        return InvoiceResponse.from(inv);
    }

    private Invoice require(UUID tenantId, UUID id) {
        return invoices.findByIdAndTenantId(id, tenantId).orElseThrow(() -> new Errors.NotFound("Invoice not found"));
    }
}
