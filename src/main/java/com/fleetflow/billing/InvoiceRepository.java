package com.fleetflow.billing;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import com.fleetflow.billing.BillingDtos.InvoiceExportData;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {
    Optional<Invoice> findByIdAndTenantId(UUID id, UUID tenantId);
    boolean existsByTenantIdAndShipmentId(UUID tenantId, UUID shipmentId);
    Page<Invoice> findByTenantId(UUID tenantId, Pageable pageable);
    Page<Invoice> findByTenantIdAndPaymentStatus(UUID tenantId, PaymentStatus status, Pageable pageable);
 @Query("""
    SELECT new com.fleetflow.billing.BillingDtos.InvoiceExportData(
        i.id,
        i.invoiceNumber,
        t.name,
        t.contactEmail,
        t.contactPhone,
        c.name,
        s.reference,
        i.currency,
        i.amount,
        i.paidAmount,
        i.issueDate,
        i.dueDate,
        str(i.paymentStatus),
        i.createdAt
    )
   FROM Invoice i
       JOIN Shipment s ON s.id = i.shipmentId
       JOIN Customer c ON c.id = i.customerId
       JOIN Tenant t ON t.id = c.tenantId
       WHERE i.id = :invoiceId
""")
Optional<InvoiceExportData> findInvoiceExportData(
        @Param("invoiceId") UUID invoiceId
);
}
