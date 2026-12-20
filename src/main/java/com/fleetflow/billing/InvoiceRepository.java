package com.fleetflow.billing;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    @Query("""
        SELECT i FROM Invoice i
        JOIN Shipment s ON s.id = i.shipmentId
        JOIN Customer c ON c.id = s.customerId
        WHERE i.id = :id AND c.tenantId = :tenantId
    """)
    Optional<Invoice> findByIdAndTenantId(
            @Param("id") UUID id,
            @Param("tenantId") UUID tenantId
    );

    @Query("""
        SELECT COUNT(i) > 0 FROM Invoice i
        JOIN Shipment s ON s.id = i.shipmentId
        JOIN Customer c ON c.id = s.customerId
        WHERE c.tenantId = :tenantId AND i.shipmentId = :shipmentId
    """)
    boolean existsByTenantIdAndShipmentId(
            @Param("tenantId") UUID tenantId,
            @Param("shipmentId") UUID shipmentId
    );

    @Query("""
        SELECT i FROM Invoice i
        JOIN Shipment s ON s.id = i.shipmentId
        JOIN Customer c ON c.id = s.customerId
        WHERE c.tenantId = :tenantId
    """)
    Page<Invoice> findByTenantId(
            @Param("tenantId") UUID tenantId,
            Pageable pageable
    );

    @Query("""
        SELECT i FROM Invoice i
        JOIN Shipment s ON s.id = i.shipmentId
        JOIN Customer c ON c.id = s.customerId
        WHERE c.tenantId = :tenantId
          AND i.paymentStatus = :status
    """)
    Page<Invoice> findByTenantIdAndPaymentStatus(
            @Param("tenantId") UUID tenantId,
            @Param("status") PaymentStatus status,
            Pageable pageable
    );


 @Query("""
    SELECT new com.fleetflow.billing.InvoiceExportData(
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
       JOIN Customer c ON c.id = s.customerId
       JOIN Tenant t ON t.id = c.tenantId
       WHERE i.id = :invoiceId
         AND c.tenantId = :tenantId
""")
Optional<InvoiceExportData> findInvoiceExportData(
        @Param("invoiceId") UUID invoiceId,
        @Param("tenantId") UUID tenantId
);

@Query("""
    SELECT new com.fleetflow.billing.CustomerContactExportData(
        cc.name,
        cc.jobTitle,
        cc.email,
        cc.phone,
        cc.primaryContact
    )
    FROM Invoice i
    JOIN Shipment s ON s.id = i.shipmentId
    JOIN Customer c ON c.id = s.customerId
    JOIN CustomerContact cc ON cc.customerId = c.id
    WHERE i.id = :invoiceId
      AND c.tenantId = :tenantId
    ORDER BY cc.primaryContact DESC, cc.name ASC
""")
List<CustomerContactExportData> findInvoiceCustomerContacts(
        @Param("invoiceId") UUID invoiceId,
        @Param("tenantId") UUID tenantId
);
}
