package com.fleetflow.billing;

import java.io.IOException;
import java.io.StringWriter;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.stereotype.Component;

/** Flat, spreadsheet-friendly representation of one invoice. */
@Component
public class InvoiceCsvRenderer {

    public String render(InvoiceExportData data) throws IOException {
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

        StringWriter out = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(out, format)) {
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
        return out.toString();
    }
}
