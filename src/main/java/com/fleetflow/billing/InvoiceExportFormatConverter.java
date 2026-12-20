package com.fleetflow.billing;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/** Accepts {@code ?format=pdf} as well as {@code ?format=PDF}. */
@Component
public class InvoiceExportFormatConverter implements Converter<String, InvoiceExportFormat> {

    @Override
    public InvoiceExportFormat convert(String source) {
        return InvoiceExportFormat.from(source);
    }
}
