package com.fleetflow.billing;

import java.io.IOException;
import java.util.UUID;
import com.fleetflow.common.Errors;
import com.fleetflow.security.CurrentUser;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InvoiceExportController {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceCsvRenderer csvRenderer;
    private final InvoicePdfRenderer pdfRenderer;

    public InvoiceExportController(
            InvoiceRepository invoiceRepository,
            InvoiceCsvRenderer csvRenderer,
            InvoicePdfRenderer pdfRenderer) {
        this.invoiceRepository = invoiceRepository;
        this.csvRenderer = csvRenderer;
        this.pdfRenderer = pdfRenderer;
    }

    /**
     * Downloads one invoice. {@code format} is {@code PDF} (default) or {@code CSV};
     * the lookup is tenant-scoped, so another company's invoice is a 404.
     */
    @GetMapping("/api/v1/export/invoices/{invoiceId}")
    @PreAuthorize("hasAuthority('invoice:read')")
    public void exportInvoice(
            HttpServletResponse response,
            @PathVariable UUID invoiceId,
            @RequestParam(defaultValue = "PDF") InvoiceExportFormat format) throws IOException {

        UUID tenantId = CurrentUser.require().tenantId();
        InvoiceExportData data = invoiceRepository.findInvoiceExportData(invoiceId, tenantId)
                .orElseThrow(() -> new Errors.NotFound("Invoice not found"));
        data = data.withCustomerContacts(invoiceRepository.findInvoiceCustomerContacts(invoiceId, tenantId));

        String filename = "invoice-" + fileSafe(data.invoiceNumber());
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");

        switch (format) {
            case PDF -> {
                byte[] pdf = pdfRenderer.render(data);
                response.setContentType("application/pdf");
                response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + ".pdf\"");
                response.setContentLength(pdf.length);
                response.getOutputStream().write(pdf);
            }
            case CSV -> {
                String csv = csvRenderer.render(data);
                response.setContentType("text/csv; charset=UTF-8");
                response.setCharacterEncoding("UTF-8");
                response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + ".csv\"");
                response.getWriter().write(csv);
            }
        }
    }

    private static String fileSafe(String value) {
        if (value == null || value.isBlank()) return "export";
        return value.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
