package com.fleetflow.billing;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record InvoiceExportData(
        UUID invoiceId,
        String invoiceNumber,
        String companyName,
        String companyEmail,
        String companyPhone,
        String customerName,
        List<CustomerContactExportData> customerContacts,
        String shipmentReference,
        String currency,
        BigDecimal amount,
        BigDecimal paidAmount,
        LocalDate issueDate,
        LocalDate dueDate,
        String paymentStatus,
        Instant createdAt
) {
    // Keeps compatibility with the existing JPQL constructor projection.
    public InvoiceExportData(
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
    ) {
        this(invoiceId, invoiceNumber, companyName, companyEmail,
                companyPhone, customerName, List.of(), shipmentReference,
                currency, amount, paidAmount, issueDate, dueDate,
                paymentStatus, createdAt);
    }

    public InvoiceExportData withCustomerContacts(
            List<CustomerContactExportData> contacts
    ) {
        return new InvoiceExportData(
                invoiceId, invoiceNumber, companyName, companyEmail,
                companyPhone, customerName, contacts, shipmentReference,
                currency, amount, paidAmount, issueDate, dueDate,
                paymentStatus, createdAt
        );
    }
}