package com.fleetflow.billing;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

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