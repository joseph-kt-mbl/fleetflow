package com.fleetflow.billing;

import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

@RestController
public class InvoiceExportController {

    private final InvoiceRepository invoiceRepository;

    public InvoiceExportController(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    @GetMapping("/export/invoices")
    public void exportInvoicesToCsv(HttpServletResponse response) throws IOException {

        response.setContentType("text/csv; charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader(
                "Content-Disposition",
                "attachment; filename=\"invoices.csv\""
        );

        List<Invoice> invoices = invoiceRepository.findAll();

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader(
                        "Invoice Number",
                        "Tenant ID",
                        "Customer ID",
                        "Shipment ID",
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

            for (Invoice invoice : invoices) {
                printer.printRecord(
                        invoice.getInvoiceNumber(),
                        invoice.getTenantId(),
                        invoice.getCustomerId(),
                        invoice.getShipmentId(),
                        invoice.getCurrency(),
                        invoice.getAmount(),
                        invoice.getPaidAmount(),
                        invoice.getIssueDate(),
                        invoice.getDueDate(),
                        invoice.getPaymentStatus(),
                        invoice.getCreatedAt()
                );
            }
        }
    }
}