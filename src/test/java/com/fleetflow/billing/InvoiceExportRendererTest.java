package com.fleetflow.billing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

class InvoiceExportRendererTest {

    private final InvoicePdfRenderer pdf = new InvoicePdfRenderer();
    private final InvoiceCsvRenderer csv = new InvoiceCsvRenderer();

    private static InvoiceExportData sample() {
        return new InvoiceExportData(
                UUID.fromString("6a2f0d2e-4b0f-4c47-9a4a-3f5a2c9b1d10"),
                "INV-2026-0042",
                "Northline Logistics",
                "ops@northline.test",
                "+31 20 555 0100",
                "Bluefin, Inc.",
                List.of(
                        new CustomerContactExportData("Noor Aydin", "Operations lead",
                                "noor@bluefin.test", "+31 6 1234 5678", true),
                        new CustomerContactExportData("Sam de Vries", null, null, null, false)),
                "SHP-000123",
                "EUR",
                new BigDecimal("1250.50"),
                new BigDecimal("250.00"),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                "PARTIALLY_PAID",
                Instant.parse("2026-12-01T10:15:30Z"));
    }

    @Test
    void pdfIsAWellFormedDocument() throws Exception {
        byte[] document = pdf.render(sample());

        assertTrue(document.length > 1_000, "PDF should contain real content, was " + document.length + " bytes");
        assertEquals("%PDF-", new String(document, 0, 5, StandardCharsets.US_ASCII));
        String tail = new String(document, Math.max(0, document.length - 1_024), 1_024, StandardCharsets.ISO_8859_1);
        assertTrue(tail.contains("%%EOF"), "PDF must be terminated with %%EOF");

        PdfReader reader = new PdfReader(document);
        try {
            assertEquals(1, reader.getNumberOfPages());
            String text = new PdfTextExtractor(reader).getTextFromPage(1);
            assertTrue(text.contains("INV-2026-0042"), text);
            assertTrue(text.contains("Northline Logistics"), text);
            assertTrue(text.contains("Bluefin, Inc."), text);
            assertTrue(text.contains("Noor Aydin"), text);
            assertTrue(text.contains("BALANCE DUE"), text);
            assertTrue(text.contains("EUR 1,250.50"), text);
            assertTrue(text.contains("PARTIALLY PAID"), text);
        } finally {
            reader.close();
        }
    }

    @Test
    void pdfSurvivesMissingOptionalDataAndUnsupportedCharacters() {
        InvoiceExportData sparse = new InvoiceExportData(
                UUID.randomUUID(), null, "Łódź 货运 Ltd", null, null, null, List.of(),
                "SHP-9", null, null, null, null, null, null, null);

        byte[] document = pdf.render(sparse);

        assertTrue(document.length > 500);
        assertEquals("%PDF-", new String(document, 0, 5, StandardCharsets.US_ASCII));
    }

    @Test
    void csvKeepsTheStableColumnSetAndEscapesValues() throws Exception {
        String rendered = csv.render(sample());
        String[] lines = rendered.split("\\R");

        assertEquals("Invoice Number,Company,Company Email,Company Phone,Customer,Shipment Reference,"
                + "Currency,Amount,Paid Amount,Issue Date,Due Date,Payment Status,Created At", lines[0]);
        assertTrue(lines[1].startsWith("INV-2026-0042,Northline Logistics,ops@northline.test,"));
        assertTrue(lines[1].contains("\"Bluefin, Inc.\""));
        assertTrue(lines[1].contains("PARTIALLY_PAID"));
        assertFalse(rendered.contains("\n\n"));
    }

    @Test
    void csvNeutralizesFormulaInjectionInTextCells() throws Exception {
        InvoiceExportData data = new InvoiceExportData(
                UUID.randomUUID(),
                "=INV-2026-0007",
                "=HYPERLINK(\"http://evil\",\"click\")",
                "+cmd|' /C calc'!A0",
                "-2+3",
                "@SUM(1,1)",
                List.of(),
                "\t=1+1",
                "@EUR",
                new BigDecimal("1200.00"),
                new BigDecimal("200.00"),
                LocalDate.of(2026, 3, 10),
                LocalDate.of(2026, 4, 9),
                "=PARTIAL",
                Instant.parse("2026-03-10T10:15:30Z")
        );

        String rendered = csv.render(data);
        CSVRecord row = parseSingleDataRow(rendered);

        assertEquals("'=INV-2026-0007", row.get("Invoice Number"));
        assertEquals("'=HYPERLINK(\"http://evil\",\"click\")", row.get("Company"));
        assertEquals("'+cmd|' /C calc'!A0", row.get("Company Email"));
        assertEquals("'-2+3", row.get("Company Phone"));
        assertEquals("'@SUM(1,1)", row.get("Customer"));
        assertEquals("'\t=1+1", row.get("Shipment Reference"));
        assertEquals("'@EUR", row.get("Currency"));
        assertEquals("1200.00", row.get("Amount"));
        assertEquals("200.00", row.get("Paid Amount"));
        assertEquals("'=PARTIAL", row.get("Payment Status"));

        // Benign text remains unchanged.
        InvoiceExportData benign = sample();
        CSVRecord benignRow = parseSingleDataRow(csv.render(benign));
        assertEquals("Northline Logistics", benignRow.get("Company"));
        assertEquals("ops@northline.test", benignRow.get("Company Email"));
        assertEquals("SHP-000123", benignRow.get("Shipment Reference"));
    }

    @Test
    void csvNeutralizesLeadingWhitespaceFormulaInjection() throws Exception {
        InvoiceExportData data = new InvoiceExportData(
                UUID.randomUUID(),
                "INV-2026-0008",
                " =1+1",
                "ops@northline.test",
                "+31 20 555 0100",
                "Bluefin, Inc.",
                List.of(),
                "SHP-1008",
                "EUR",
                new BigDecimal("10.00"),
                new BigDecimal("0.00"),
                LocalDate.of(2026, 3, 10),
                LocalDate.of(2026, 4, 9),
                "UNPAID",
                Instant.parse("2026-03-10T10:15:30Z")
        );

        CSVRecord row = parseSingleDataRow(csv.render(data));
        assertEquals("' =1+1", row.get("Company"));
    }

    private static CSVRecord parseSingleDataRow(String rendered) throws IOException {
        try (CSVParser parser = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .build()
                .parse(new StringReader(rendered))) {
            List<CSVRecord> rows = parser.getRecords();
            assertEquals(1, rows.size());
            return rows.get(0);
        }
    }
}
