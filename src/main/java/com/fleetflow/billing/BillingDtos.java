package com.fleetflow.billing;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class BillingDtos {
    private BillingDtos() {}

    public record CreateInvoiceRequest(@NotNull UUID shipmentId, @NotNull @Positive BigDecimal amount,
                                       @NotBlank @Pattern(regexp = "[A-Za-z]{3}") String currency, LocalDate dueDate) {}

    public record PaymentUpdateRequest(@NotNull PaymentStatus paymentStatus, @PositiveOrZero BigDecimal paidAmount) {}

    public record InvoiceResponse(UUID id, String invoiceNumber, UUID customerId, UUID shipmentId, String currency,
                                  BigDecimal amount, BigDecimal paidAmount, LocalDate issueDate, LocalDate dueDate,
                                  PaymentStatus paymentStatus, Instant createdAt) {
        public static InvoiceResponse from(Invoice i) {
            return new InvoiceResponse(i.getId(), i.getInvoiceNumber(), i.getCustomerId(), i.getShipmentId(), i.getCurrency(),
                    i.getAmount(), i.getPaidAmount(), i.getIssueDate(), i.getDueDate(), i.getPaymentStatus(), i.getCreatedAt());
        }
    }
    public record InvoiceExportData(
        UUID invoiceId,
        String invoiceNumber,
        String companyName,
        String companyEmail,
        String companyPhone,
        String customerName,
        String shipmentReference,
        String currency,
        BigDecimal amount,
        BigDecimal paidAmount,
        LocalDate issueDate,
        LocalDate dueDate,
        String paymentStatus,
        Instant createdAt
) {}
}
