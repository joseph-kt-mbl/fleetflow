package com.fleetflow.billing;

import java.io.IOException;
import java.util.UUID;
import com.fleetflow.common.Errors;
import com.fleetflow.security.CurrentUser;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InvoiceExportController {

    private final InvoiceRepository invoiceRepository;

    public InvoiceExportController(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    @GetMapping("/api/v1/export/invoices/{invoiceId}")
    @PreAuthorize("hasAuthority('invoice:read')")
    public void exportInvoicesToCsv(HttpServletResponse response, @PathVariable UUID invoiceId) throws IOException {

        // Look up first, so a 404 isn't sent as a CSV file
        InvoiceExportData data = invoiceRepository.findInvoiceExportData(invoiceId, CurrentUser.require().tenantId())
                .orElseThrow(() -> new Errors.NotFound("Invoice not found"));

        response.setContentType("text/csv; charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"invoice-" + data.invoiceNumber() + ".csv\"");

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader(
                        "Invoice Number",
                        "Company",
                        "Company Email",
                        "Company Phone",
                        "Customer",
                        "Shipment Reference",
                        "Currency",
                        "Amount",
                        "Paid Amount",
                        "Issue Date",
                        "Due Date",
                        "Payment Status",
                        "Created At"
                )
                .build();

        try (CSVPrinter printer = new CSVPrinter(response.getWriter(), format)) {
            printer.printRecord(
                    data.invoiceNumber(),
                    data.companyName(),
                    data.companyEmail(),
                    data.companyPhone(),
                    data.customerName(),
                    data.shipmentReference(),
                    data.currency(),
                    data.amount(),
                    data.paidAmount(),
                    data.issueDate(),
                    data.dueDate(),
                    data.paymentStatus(),
                    data.createdAt());
        }
    }
}