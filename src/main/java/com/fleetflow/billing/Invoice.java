package com.fleetflow.billing;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One invoice per delivered shipment in the MVP. Amount fields are immutable once issued. */
@Entity
@Table(name = "invoices")
public class Invoice extends BaseEntity {
    @Column(nullable = false) private UUID tenantId;
    @Column(nullable = false) private String invoiceNumber;
    @Column(nullable = false) private UUID customerId;
    @Column(nullable = false) private UUID shipmentId;
    @Column(nullable = false) private String currency;
    @Column(nullable = false) private BigDecimal amount;
    @Column(nullable = false) private BigDecimal paidAmount = BigDecimal.ZERO;
    @Column(nullable = false) private LocalDate issueDate;
    @Column(nullable = false) private LocalDate dueDate;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private PaymentStatus paymentStatus = PaymentStatus.UNPAID;
    @Column(nullable = false) private UUID createdBy;
    @Column(nullable = false) private Instant createdAt = Instant.now();
    @Column(nullable = false) private Instant updatedAt = Instant.now();

    protected Invoice() {}
    public Invoice(UUID tenantId, String invoiceNumber, UUID customerId, UUID shipmentId, String currency,
                   BigDecimal amount, LocalDate issueDate, LocalDate dueDate, UUID createdBy) {
        this.tenantId = tenantId; this.invoiceNumber = invoiceNumber; this.customerId = customerId;
        this.shipmentId = shipmentId; this.currency = currency; this.amount = amount;
        this.issueDate = issueDate; this.dueDate = dueDate; this.createdBy = createdBy;
    }

    public UUID getTenantId() { return tenantId; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public UUID getCustomerId() { return customerId; }
    public UUID getShipmentId() { return shipmentId; }
    public String getCurrency() { return currency; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public LocalDate getIssueDate() { return issueDate; }
    public LocalDate getDueDate() { return dueDate; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public Instant getCreatedAt() { return createdAt; }

    public void applyPayment(PaymentStatus status, BigDecimal paid) {
        this.paymentStatus = status; this.paidAmount = paid; this.updatedAt = Instant.now();
    }
}
