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
                    csvSafe(data.invoiceNumber()),
                    csvSafe(data.companyName()),
                    csvSafe(data.companyEmail()),
                    csvSafe(data.companyPhone()),
                    csvSafe(data.customerName()),
                    csvSafe(data.shipmentReference()),
                    csvSafe(data.currency()),
                    data.amount(),
                    data.paidAmount(),
                    data.issueDate(),
                    data.dueDate(),
                    csvSafe(data.paymentStatus()),
                    data.createdAt());
        }
        return out.toString();
    }

    /**
     * Prevents spreadsheet formula injection when the CSV is opened in Excel/LibreOffice/Sheets.
     * Prefixes a single quote to text values whose first non-whitespace character is a formula trigger.
     */
    private static String csvSafe(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        char first = value.stripLeading().isEmpty() ? value.charAt(0) : value.stripLeading().charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }
}
