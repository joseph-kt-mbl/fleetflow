package com.fleetflow.billing;

import java.util.Locale;

/** Formats offered by the invoice export endpoint. */
public enum InvoiceExportFormat {
    PDF,
    CSV;

    public static InvoiceExportFormat from(String value) {
        if (value == null || value.isBlank()) return PDF;
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "pdf" -> PDF;
            case "csv" -> CSV;
            default -> throw new IllegalArgumentException("Unsupported invoice export format: " + value);
        };
    }
}
